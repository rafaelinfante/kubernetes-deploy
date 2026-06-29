# kubernetes-deploy

[![CI](https://github.com/rafaelinfante/kubernetes-deploy/actions/workflows/ci.yml/badge.svg)](https://github.com/rafaelinfante/kubernetes-deploy/actions/workflows/ci.yml)
[![CodeQL](https://github.com/rafaelinfante/kubernetes-deploy/actions/workflows/codeql.yml/badge.svg)](https://github.com/rafaelinfante/kubernetes-deploy/actions/workflows/codeql.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
![Kubernetes](https://img.shields.io/badge/Kubernetes-1.36-326CE5?logo=kubernetes&logoColor=white)
![Helm](https://img.shields.io/badge/Helm-chart-0F1689?logo=helm&logoColor=white)
![Argo CD](https://img.shields.io/badge/Argo%20CD-GitOps-EF7B4D?logo=argo&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0-6DB33F?logo=springboot&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-multi--arch-2496ED?logo=docker&logoColor=white)

A production-shaped Kubernetes deployment of a Spring Boot service — Helm chart, liveness/readiness/startup
probes, horizontal autoscaling, config and secrets, an ingress, per-environment overlays, and a GitOps path —
that comes up on a local **kind** cluster with a single `make up`.

I built this because "containerized" and "production-deployed" are not the same thing. Most of my services
already run in Docker; this repo is the layer that takes one of them to a real cluster and makes it behave:
self-healing probes, autoscaling on live metrics, zero-downtime rollouts, 12-factor config, and a delivery
path that doesn't involve anyone running `kubectl apply` by hand.

> **About the workload.** The thing being deployed, `store-api`, is a small Spring Boot service I wrote as an
> honest stand-in for a real application (my [payment-gateway-service](https://github.com/rafaelinfante) or
> [subscription-manager](https://github.com/rafaelinfante)). It exposes exactly the surface a deployment needs
> to prove itself — actuator probes on a separate management port, Prometheus metrics, config-from-environment,
> a CPU-load endpoint to drive the autoscaler, and an `/api/info` endpoint that tells you *which pod* answered.
> Its tiny product catalog deliberately echoes the catalog domain from my `legacy-to-modern-refactor` repo. The
> point of this project is the deployment, so the app is kept minimal on purpose — and the whole thing runs with
> no cloud account and no keys.

## Why orchestration (beyond `docker compose`)

`docker compose up` gives you containers on one host. A cluster gives you the things you actually need in
production, and this repo demonstrates each one as code:

| Concern | How it's handled here |
|---|---|
| A container dies | `livenessProbe` restarts it; `readinessProbe` keeps traffic off it until it's ready |
| A deploy ships a bug | `RollingUpdate` with `maxUnavailable: 0` + graceful shutdown = zero-downtime, and easy rollback |
| Traffic spikes | `HorizontalPodAutoscaler` adds pods based on CPU from metrics-server |
| Config differs per env | `ConfigMap` + `Secret`, overlaid per environment (dev/prod) |
| A node is drained | `PodDisruptionBudget` keeps a minimum available |
| Someone exec's into a pod | non-root, read-only root filesystem, all capabilities dropped |
| How does it get there | Helm or kustomize, driven by CI or Argo CD — not by hand |

## Architecture

```mermaid
flowchart LR
  client([curl / browser]) -->|store-api.localtest.me| ing[ingress-nginx]
  ing --> svc[Service :80]
  svc --> app

  subgraph pod["store-api pod (x N)"]
    app["app :8080"]
    mgmt["management :8081 — /actuator/*"]
  end

  cm[ConfigMap] -. STORE_* env .-> pod
  sec[Secret] -. STORE_API_TOKEN .-> pod
  ms[metrics-server] -->|reads CPU| hpa[HPA]
  hpa -->|scales| dep[Deployment]
  pdb[PodDisruptionBudget] -. protects .- dep
```

The application port (`8080`) is the only thing the Service and Ingress expose. Actuator — probes and the
Prometheus endpoint — lives on a **separate management port (`8081`)** that never leaves the pod network.

## Run it in 30 seconds

Requirements: Docker, `kind`, `kubectl`, `helm`, and `make`.

```bash
make up
```

That one command creates a kind cluster wired for ingress, installs ingress-nginx and metrics-server, builds
and loads the image, and installs the chart. Then:

```bash
curl http://store-api.localtest.me/api/info
# {"app":"store-api","version":"1.0.0","instance":"store-api-89484878b-mwx9n","region":"dev", ...}
```

(`*.localtest.me` always resolves to `127.0.0.1`, so there's nothing to add to `/etc/hosts`.)

`make help` lists every target. `make down` deletes the cluster.

## The demos

### Watch the autoscaler react under load

![store-api scaling from 1 to 5 replicas under load](docs/hpa-demo.gif)

`make up` deploys the **dev** overlay, which runs a fixed single replica (no HPA) for fast iteration.
Switch on autoscaling for the demo, then drive load:

```bash
make demo-hpa     # redeploy with the HPA on (min 1 / max 5, 50% CPU target)
# terminal 1
kubectl -n store-api get hpa store-api --watch
# terminal 2
make load
```

The load generator hammers `/api/load`, CPU climbs past the 50% target, and the HPA scales out:

```
TARGETS         REPLICAS
cpu: 8%/50%     1
cpu: 2018%/50%  4
cpu: 30854%/50% 5     <- capped at maxReplicas
```

When the load stops, it scales back down after the stabilization window.

### Roll out a new version with no downtime

```bash
make rollout      # kubectl rollout restart + status
```

`maxUnavailable: 0` means a new pod must be *ready* before an old one is removed, and Spring Boot flips its
readiness state to `REFUSING_TRAFFIC` on `SIGTERM` so in-flight requests drain first.

### See readiness probes do their job

```bash
# Tell one instance to report unready, without killing it:
curl -X POST http://store-api.localtest.me/api/admin/readiness/down
```

Its `readinessProbe` starts failing, the endpoints controller pulls it from the Service, traffic stops — but
liveness still passes, so it is **not** restarted. Flip it back with `.../readiness/up`.

## What's in the chart

`chart/store-api/` is a conventional Helm chart (`helm create` layout, hardened). The pieces worth calling out:

- **Probes** — `startupProbe` shields a cold JVM; `livenessProbe` restarts a wedged process (and deliberately
  excludes external dependencies, so a DB blip can't trigger a restart loop); `readinessProbe` gates traffic.
  All three hit `/actuator/health/*` on the management port.
- **Autoscaling** — an HPA on CPU utilization. The container sets a CPU **request**, which is the denominator the
  HPA divides by — without it you get `<unknown>/50%` and no scaling. (That's the single most common reason an
  HPA silently does nothing.)
- **Config & secrets** — non-secret values render into a `ConfigMap`, the API token into a `Secret`, both injected
  as `STORE_*` env vars. A `checksum/config` pod annotation rolls the deployment automatically when either changes.
- **Graceful shutdown** — `terminationGracePeriodSeconds` plus a native `preStop` sleep give the endpoints
  controller time to deregister the pod before the JVM stops.
- **Security context** — `runAsNonRoot`, `readOnlyRootFilesystem`, `allowPrivilegeEscalation: false`, all
  capabilities dropped, `seccompProfile: RuntimeDefault`, and a `ServiceAccount` with no mounted token (the app
  calls no Kubernetes API).
- **Resilience** — a `PodDisruptionBudget`, and an opt-in least-privilege `NetworkPolicy`.

Per-environment differences live in `values-dev.yaml` (one replica, no autoscaling) and `values-prod.yaml` (HA
replicas, autoscaling, anti-affinity, NetworkPolicy on, secret managed out-of-band, TLS).

```bash
helm install store-api chart/store-api -f chart/store-api/values-prod.yaml --dry-run=server   # validate prod
```

## Two ways to deploy, one GitOps path

- **Helm** (`chart/store-api/`) is the primary, maintained package — it's what `make up`, CI, and Argo CD use.
- **kustomize** (`deploy/kustomize/`) renders the same workload with plain manifests plus `base` + `overlays/{dev,prod}`,
  for when you'd rather not template. The prod overlay adds an HPA, a PDB, a real hostname, and resource bumps, and
  shows the kustomize idioms — generator hash suffixes for config rollout, namespaces, and a JSON-6902 patch that hands
  the replica count to the HPA. It mirrors the chart's *shape* rather than every feature; the Helm chart stays the
  maintained, fuller path (TLS, NetworkPolicy, the values schema).

  ```bash
  kubectl apply -k deploy/kustomize/overlays/dev
  ```

- **Argo CD** (`deploy/argocd/`) is the GitOps deploy path: an `AppProject` and dev/prod `Application`s that sync
  the Helm chart with per-environment values (`prune` + `selfHeal`). Point Argo CD at this repo and the cluster
  converges to git — no `kubectl apply` in the loop.

## CI

`.github/workflows/ci.yml` runs on every push and PR:

1. **Build & test** the Spring Boot service (`mvnw verify`).
2. **Lint & validate** the chart — `helm lint --strict`, `ct lint`, `kubeconform` against the Kubernetes 1.36
   schemas, and a `kustomize build` of both overlays.
3. **Smoke test on kind** — spin up a real cluster (`helm/kind-action`), install the add-ons, deploy, curl the
   service *through the ingress*, and run `helm test`. This is the test that proves the manifests actually work,
   not just that they parse.
4. **Build & push** the multi-arch image to GHCR (on `main`).

Plus CodeQL and Dependabot (Maven, Docker, and Actions).

## Design decisions

- **Spring Boot 4.0 / Java 21.** For a brand-new reference deployment I target the current GA line — Boot 4.0.x
  on Java 21 — so the repo stays aligned with where the framework is heading. (My other portfolio repos run
  Boot 3.5, a solid and supported choice; Boot 4 here is the deliberate, forward-looking pick for a greenfield
  service.) Boot 4 also splits the test slices into separate modules, which is why the build pulls in
  `spring-boot-webmvc-test` explicitly.
- **A separate management port.** Actuator on `8081`, never routed through the Ingress, so probes and the
  Prometheus endpoint aren't reachable from outside the cluster. The Service exposes only the app port.
- **No CPU limit, memory limit == request.** A CPU limit causes CFS throttling that hurts a latency-sensitive
  JVM; pinning memory request to limit gives the pod a stable QoS. The HPA still needs the CPU *request*, which
  is set.
- **kind for local.** It's a real Kubernetes API server (1.36 here) in Docker — the manifests are validated
  against the same API they'd hit in a managed cluster, with no cloud account and no cost.
- **Pinned, not floating.** Node image (by digest), ingress-nginx, metrics-server, and Action versions are all
  pinned so a `git clone` six months from now still builds the same way.

## Testing

- **Unit/web** — the service has JUnit 5 + MockMvc tests for the catalog, info, load, and readiness endpoints.
- **Chart** — `helm lint`, `ct lint`, and `kubeconform` schema validation.
- **End to end** — the kind smoke test deploys the chart to a live cluster and exercises it through the ingress,
  including `helm test`. Run the whole thing locally with `make up && make test`.

## Roadmap

- **Managed cluster via Terraform** — the same chart against an EKS/GKE cluster provisioned as IaC (reviewable
  without necessarily spending on cloud).
- **Gateway API.** The ecosystem is moving toward the Gateway API (via Envoy Gateway or similar); the ingress
  here is intentionally thin so the swap is small.
- **Progressive delivery** — canary/blue-green with Argo Rollouts instead of a plain RollingUpdate.
- **Secrets** — wire `values-prod`'s `existingSecret` to External Secrets Operator or Sealed Secrets.
- **Prometheus Operator** — a `ServiceMonitor` and packaged alert rules instead of scrape annotations.
