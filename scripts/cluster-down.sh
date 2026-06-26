#!/usr/bin/env bash
# Tear down the local kind cluster.
source "$(dirname "$0")/lib.sh"

kind delete cluster --name "$CLUSTER_NAME"
