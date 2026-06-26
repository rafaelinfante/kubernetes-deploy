#!/usr/bin/env bash
# Install the two cluster add-ons store-api needs: ingress-nginx (to expose the Service) and
# metrics-server (to feed the HPA). Assumes a cluster already exists — used by both the local
# workflow (scripts/cluster-up.sh) and CI (after helm/kind-action creates the cluster).
source "$(dirname "$0")/lib.sh"

echo "==> Installing ingress-nginx"
# Fetch with curl and pipe to kubectl so it works even where kubectl can't reach the URL directly
# (restrictive networks / proxies).
curl -fsSL "$INGRESS_NGINX_MANIFEST" | kubectl apply -f -
# The admission webhook rejects Ingress creation until the controller is up, so wait for it.
kubectl wait --namespace ingress-nginx --for=condition=ready pod \
  --selector=app.kubernetes.io/component=controller --timeout=180s

echo "==> Installing metrics-server"
curl -fsSL "$METRICS_SERVER_MANIFEST" | kubectl apply -f -
# kind's kubelet serves a self-signed cert that metrics-server won't trust by default; without this
# the Metrics API stays empty and the HPA never gets CPU numbers. Patch idempotently.
if ! kubectl get deployment metrics-server -n kube-system \
      -o jsonpath='{.spec.template.spec.containers[0].args}' | grep -q -- '--kubelet-insecure-tls'; then
  kubectl patch deployment metrics-server -n kube-system --type=json \
    -p='[{"op":"add","path":"/spec/template/spec/containers/0/args/-","value":"--kubelet-insecure-tls"}]'
fi
kubectl -n kube-system rollout status deployment metrics-server --timeout=120s
