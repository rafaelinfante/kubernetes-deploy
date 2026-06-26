#!/usr/bin/env bash
# Create a kind cluster wired for ingress, then install the add-ons store-api needs.
source "$(dirname "$0")/lib.sh"

if kind get clusters 2>/dev/null | grep -qx "$CLUSTER_NAME"; then
  echo "kind cluster '$CLUSTER_NAME' already exists, reusing it"
else
  echo "==> Creating kind cluster '$CLUSTER_NAME'"
  kind create cluster --name "$CLUSTER_NAME" --config "$ROOT_DIR/deploy/kind/kind-config.yaml"
fi

"$(dirname "$0")/install-addons.sh"

echo "==> Cluster '$CLUSTER_NAME' is ready"
