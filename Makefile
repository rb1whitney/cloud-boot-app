# Cloud Boot App - Modernized Makefile for Local Linting & Testing
SHELL := /bin/bash

# Tool Discovery Logic
HOMEBREW_BIN := /home/linuxbrew/.linuxbrew/bin
MVN       := $(shell which mvn || echo $(HOMEBREW_BIN)/mvn)
TERRAFORM := $(shell which terraform || echo $(HOMEBREW_BIN)/terraform)
TFLINT    := $(shell which tflint || echo $(HOMEBREW_BIN)/tflint)
HELM      := $(shell which helm || echo $(HOMEBREW_BIN)/helm)
OPA       := $(shell which opa || echo $(HOMEBREW_BIN)/opa)
# Tool Discovery Logic (Prioritize PATH, fallback to Homebrew/Local)
# Usage: $(call BIN_DISCOVERY,toolname)
BIN_DISCOVERY = $(shell which $(1) 2>/dev/null || ls /usr/local/bin/$(1) 2>/dev/null || ls /home/linuxbrew/.linuxbrew/bin/$(1) 2>/dev/null || echo $(1))

MVN       := $(call BIN_DISCOVERY,mvn)
TERRAFORM := $(call BIN_DISCOVERY,terraform)
TFLINT    := $(call BIN_DISCOVERY,tflint)
HELM      := $(call BIN_DISCOVERY,helm)
OPA       := $(call BIN_DISCOVERY,opa)
HADOLINT  := $(call BIN_DISCOVERY,hadolint)
CHECKOV   := $(call BIN_DISCOVERY,checkov)
GATOR     := $(call BIN_DISCOVERY,gator)
TRIVY     := $(call BIN_DISCOVERY,trivy)
.PHONY: lint lint-java lint-hcl lint-helm lint-opa lint-gator lint-docker lint-security scan-image test test-java test-iac debug-env



# Default target runs all linters including static security scans
lint: debug-env lint-crossplane lint-java lint-hcl lint-helm lint-opa lint-gator lint-docker lint-security


.NOTPARALLEL:

debug-env:
	@echo "==> Debugging Environment..."
	@echo "PATH: $(PATH)"
	@echo "HADOLINT Location: $(HADOLINT)"
	@echo "TFLINT Location: $(TFLINT)"
	@$(HADOLINT) --version || echo "Warning: Hadolint not found. Skipping docker lint."

# 1. Java Linting (Maven)
lint-java:
	@echo "==> Compiling Java with Maven..."
	$(MVN) compile

# 2. Terraform/HCL Linting & Validation
lint-hcl:
	@echo "==> Running Terraform Format Check..."
	$(TERRAFORM) fmt -recursive -check terraform/
	@echo "==> Validating Terraform Modules..."
	find terraform/ -name "*.tf" -exec dirname {} \; | sort -u | xargs -I {} sh -c "cd {} && $(TERRAFORM) init -backend=false && $(TERRAFORM) validate"
	@echo "==> Initializing TFLint..."
	$(TFLINT) --init --config $(shell pwd)/.tflint.hcl
	@echo "==> Running TFLint..."
	find terraform/ -name "*.tf" -exec dirname {} \; | sort -u | xargs -I {} $(TFLINT) --chdir={} --config $(shell pwd)/.tflint.hcl

# 3. Helm Chart Linting
lint-helm:
	@echo "==> Linting Helm Chart..."
	$(HELM) lint helm/cloud-boot-app

# 4. OPA Policy Linting & Testing
lint-opa:
	@echo "==> Validating OPA Policy logic (Rego Tests)..."
	$(OPA) test gatekeeper/tests/ -v

# 5. Gatekeeper Policy Validation (Gator)
lint-gator:
	@echo "==> Validating Gatekeeper Constraints (Gator)..."
	@if [ -x "$(GATOR)" ] || which gator >/dev/null 2>&1; then \
		$(GATOR) verify gatekeeper/templates/ gatekeeper/constraints/ helm/cloud-boot-app/; \
	else \
		echo "Skipping Gator: binary not found in PATH or standard locations."; \
	fi


# 5. Dockerfile Linting
lint-docker:
	@echo "==> Linting Dockerfile..."
	@if [ -x "$(HADOLINT)" ] || which hadolint >/dev/null 2>&1; then \
		$(HADOLINT) Dockerfile; \
	else \
		echo "Skipping Hadolint: binary not found in PATH or standard locations."; \
	fi

# 6. Infrastructure Security Scan (Checkov)
lint-security:
	@echo "==> Running Security Scan (Checkov)..."
	@if [ -x "$(CHECKOV)" ] || which checkov >/dev/null 2>&1; then \
		$(CHECKOV) -d terraform/ --quiet --compact; \
		$(CHECKOV) -d helm/cloud-boot-app --var namespace=cloud-boot-app --quiet --compact; \
	else \
		echo "Skipping Checkov: binary not found in PATH or standard locations."; \
	fi

# 7. Container Image Security Scan (Trivy)
scan-image:
	@echo "==> Scanning Container Image (Trivy)..."
	@if [ -x "$(TRIVY)" ] || which trivy >/dev/null 2>&1; then \
		$(TRIVY) image cloud-boot-app:latest; \
	else \
		echo "Skipping Trivy: binary not found in PATH or standard locations."; \
	fi

# Testing Targets
test: test-java

test-java:
	@echo "==> Running JUnit tests..."
	$(MVN) test

# Manual Infrastructure Tests (Expensive/Credential-dependent)
test-iac:
	@echo "==> Running Terraform Logic Tests (Requires AWS Credentials)..."
	find terraform/ -type d -name "tests" -exec dirname {} \; | sort -u | xargs -I {} sh -c "cd {} && $(TERRAFORM) init -backend=false && $(TERRAFORM) test"

# Operational Verification Targets
.PHONY: test-local test-cloud verify-claims

test-local:
	@echo "==> Deploying locally with Skaffold (Postgres)..."
	skaffold run -p local
	@echo "==> Verifying Postgres claim..."
	kubectl get pvc -l app.kubernetes.io/name=postgres

test-cloud:
	@echo "==> Deploying to cloud with Skaffold (provisioned PostgreSQL)..."
	@test -n "$$DATABASE_HOST" && test -n "$$DATABASE_SECRET" || { echo "Set DATABASE_HOST to the provisioned instance and DATABASE_SECRET to the Secret with its login"; exit 1; }
	skaffold run -p cloud
	@echo "==> Verifying the app reaches its database (readiness includes it)..."
	kubectl rollout status deployment -l app.kubernetes.io/name=cloud-boot-app --timeout=180s

verify-claims:
	@echo "==> Checking CloudBootApp custom resource status..."
	kubectl get cloudbootapp -o wide

# Crossplane provider switch: make crossplane-apply PROVIDER=aws|gcp|local
PROVIDERS := aws gcp local
PROVIDER ?= local
.PHONY: lint-crossplane check-provider crossplane-apply crossplane-delete

# Every provider needs a composition and a claim that selects it
lint-crossplane:
	@echo "==> Checking Crossplane provider files..."
	@for p in $(PROVIDERS); do \
		grep -q "provider: $$p" crossplane/compositions/composition-$$p.yaml || { echo "composition-$$p.yaml: missing label provider: $$p"; exit 1; }; \
		grep -q "provider: $$p" crossplane/claim-$$p.yaml || { echo "claim-$$p.yaml: does not select provider: $$p"; exit 1; }; \
	done
	python3 bin/check_databases.py

check-provider:
	@echo " $(PROVIDERS) " | grep -q " $(PROVIDER) " || { echo "PROVIDER must be one of: $(PROVIDERS)"; exit 1; }

crossplane-apply: check-provider
	kubectl apply -f crossplane/apis/xcloudbootapps.yaml
	kubectl wait --for=condition=Established xrd/xcloudbootapps.database.example.org --timeout=120s
	kubectl apply -f crossplane/compositions/composition-$(PROVIDER).yaml
	kubectl apply -f crossplane/claim-$(PROVIDER).yaml

# Deleting a claim deletes the resources it created, including databases
crossplane-delete: check-provider
	kubectl delete -f crossplane/claim-$(PROVIDER).yaml

# Zero-cost shift-left Trivy security gates (CLI parity with CI)
TRIVY_IMAGE ?= cloud-boot-app:local
.PHONY: trivy-config trivy-fs trivy-image trivy-scan
trivy-config:
	@echo "==> Running Trivy IaC/K8s/Dockerfile config audit..."
	trivy config --ignorefile .trivyignore.yaml --severity HIGH,CRITICAL Dockerfile helm/ terraform/ crossplane/
trivy-fs:
	@echo "==> Running Trivy filesystem & dependency vulnerability scan..."
	trivy fs --ignorefile .trivyignore.yaml --ignore-unfixed --severity HIGH,CRITICAL --exit-code 1 .
trivy-image:
	@echo "==> Running Trivy container image scan & CycloneDX SBOM generation..."
	trivy image --ignorefile .trivyignore.yaml --ignore-unfixed --severity HIGH,CRITICAL --exit-code 1 $(TRIVY_IMAGE)
	trivy image --format cyclonedx --output target/sbom-cloud-boot-app.cdx.json $(TRIVY_IMAGE)
trivy-scan: trivy-config trivy-fs
