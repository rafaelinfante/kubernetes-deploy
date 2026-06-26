#!/usr/bin/env bash
# Shared configuration for the local kind workflow. Pinned versions live here so there is a single
# place to bump them.
set -euo pipefail

CLUSTER_NAME="${CLUSTER_NAME:-store-api}"
NAMESPACE="${NAMESPACE:-store-api}"
RELEASE="${RELEASE:-store-api}"
IMAGE="${IMAGE:-store-api:1.0.0}"

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

KIND_NODE_IMAGE="kindest/node:v1.36.1@sha256:3489c7674813ba5d8b1a9977baea8a6e553784dab7b84759d1014dbd78f7ebd5"
INGRESS_NGINX_MANIFEST="https://raw.githubusercontent.com/kubernetes/ingress-nginx/controller-v1.15.1/deploy/static/provider/kind/deploy.yaml"
METRICS_SERVER_MANIFEST="https://github.com/kubernetes-sigs/metrics-server/releases/download/v0.8.1/components.yaml"
