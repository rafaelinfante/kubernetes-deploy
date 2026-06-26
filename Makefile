# Local cloud-native workflow for store-api on kind.
SHELL := /usr/bin/env bash

CLUSTER   ?= store-api
NAMESPACE ?= store-api
RELEASE   ?= store-api
IMAGE     ?= store-api:1.0.0
CHART     ?= chart/store-api

IMAGE_TAG  := $(lastword $(subst :, ,$(IMAGE)))
# Strip only the trailing :tag, so a host:port registry (localhost:5000/store-api) survives.
IMAGE_REPO := $(patsubst %:$(IMAGE_TAG),%,$(IMAGE))

export CLUSTER_NAME := $(CLUSTER)
export NAMESPACE
export RELEASE
export IMAGE

.DEFAULT_GOAL := help

.PHONY: help
help: ## Show this help
	@grep -hE '^[a-zA-Z0-9_-]+:.*?## ' $(MAKEFILE_LIST) \
		| awk 'BEGIN{FS=":.*?## "}{printf "  \033[36m%-14s\033[0m %s\n", $$1, $$2}'

.PHONY: up
up: cluster image load-image deploy ## One command: create the cluster and deploy store-api (dev)
	# On a re-run the image tag is unchanged, so helm upgrade won't roll the pods — force it so the
	# freshly built image is the one running.
	kubectl -n $(NAMESPACE) rollout restart deploy/$(RELEASE)
	kubectl -n $(NAMESPACE) rollout status deploy/$(RELEASE) --timeout=120s
	@echo
	@echo "store-api is up. Try:  curl http://store-api.localtest.me/api/info"

.PHONY: cluster
cluster: ## Create the kind cluster with ingress-nginx + metrics-server
	./scripts/cluster-up.sh

.PHONY: image
image: ## Build the store-api container image
	docker build -t $(IMAGE) store-api

.PHONY: load-image
load-image: ## Load the image into the kind cluster
	kind load docker-image $(IMAGE) --name $(CLUSTER)

.PHONY: deploy
deploy: ## Install/upgrade the chart with the dev overlay
	helm upgrade --install $(RELEASE) $(CHART) \
		--namespace $(NAMESPACE) --create-namespace \
		-f $(CHART)/values-dev.yaml \
		--set image.repository=$(IMAGE_REPO) --set image.tag=$(IMAGE_TAG) \
		--wait --timeout 180s

.PHONY: deploy-prod
deploy-prod: ## Server-side dry-run of the prod overlay (validates against the live API)
	helm upgrade --install $(RELEASE) $(CHART) \
		--namespace $(NAMESPACE) --create-namespace \
		-f $(CHART)/values-prod.yaml \
		--set image.repository=$(IMAGE_REPO) --set image.tag=$(IMAGE_TAG) \
		--dry-run=server

.PHONY: demo-hpa
demo-hpa: ## Redeploy with autoscaling on (min 1 / max 5 / 50% CPU) for the HPA demo
	helm upgrade --install $(RELEASE) $(CHART) \
		--namespace $(NAMESPACE) --create-namespace \
		-f $(CHART)/values-dev.yaml \
		--set image.repository=$(IMAGE_REPO) --set image.tag=$(IMAGE_TAG) \
		--set autoscaling.enabled=true --set autoscaling.minReplicas=1 \
		--set autoscaling.maxReplicas=5 --set autoscaling.targetCPUUtilizationPercentage=50 \
		--wait --timeout 180s
	@echo "Watch it:  kubectl -n $(NAMESPACE) get hpa $(RELEASE) --watch   then in another shell:  make load"

.PHONY: load
load: ## Drive load to watch the HPA scale out
	./scripts/load-test.sh

.PHONY: rollout
rollout: ## Trigger a rolling update and watch it stay available
	kubectl -n $(NAMESPACE) rollout restart deploy/$(RELEASE)
	kubectl -n $(NAMESPACE) rollout status deploy/$(RELEASE)

.PHONY: status
status: ## Show the deployed objects
	kubectl -n $(NAMESPACE) get deploy,pod,svc,ingress,hpa,pdb -o wide

.PHONY: test
test: ## Run the chart's helm tests against the release
	helm test $(RELEASE) -n $(NAMESPACE)

.PHONY: lint
lint: ## Lint the chart
	helm lint $(CHART) --strict
	helm lint $(CHART) -f $(CHART)/values-prod.yaml --strict

.PHONY: template
template: ## Render the chart (dev overlay)
	helm template $(RELEASE) $(CHART) -f $(CHART)/values-dev.yaml

.PHONY: validate
validate: ## Render and validate manifests against the k8s schemas (needs network for kubeconform)
	helm template $(RELEASE) $(CHART) | kubeconform -strict -summary -kubernetes-version 1.36.0
	helm template $(RELEASE) $(CHART) -f $(CHART)/values-prod.yaml | kubeconform -strict -summary -kubernetes-version 1.36.0

.PHONY: down
down: ## Delete the kind cluster
	./scripts/cluster-down.sh
