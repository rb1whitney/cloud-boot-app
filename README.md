# Cloud Boot Application
[![Status](https://travis-ci.org/rb1whitney/cloud-boot-app.svg?branch=master)](https://travis-ci.org/rb1whitney/cloud-boot-app)

## 0. Unified Agentic Standard (UAS)
This project follows the **Unified Agentic Standard**. All cognitive logic, orchestration rules, and specialist instructions are resident in the `.agent/` hub.

## 1. Strategic Architecture Overview
The **Cloud-Boot-App** is a high-performance, reference-grade Java backend engineered for secure, scalable orchestration within an AWS-managed Kubernetes ecosystem.

```mermaid
graph TD
    USER["End User"] --> WAF["AWS WAF / CloudFront"]
    WAF --> ALB["AWS Application Load Balancer"]
    subgraph "Kubernetes (EKS)"
        ING["Nginx Ingress Controller"]
        ALB --> ING
        subgraph "Pod Boundary (Distroless)"
            APP["Spring Boot 4.0 Service"]
            ACT["Spring Actuator (Metrics)"]
            APP --- ACT
        end
        ING --> APP
    end
    subgraph "Data & Persistence"
        RDS["AWS RDS (Aurora)"]
        S3["AWS S3 (Encrypted)"]
        APP --> RDS
        APP --> S3
    end
    subgraph "Control Plane (GitOps)"
        ARGO["ArgoCD"]
        XP["Crossplane v2"]
        ARGO -->|Sync| ING
        ARGO -->|Sync| APP
        XP -->|Manage| RDS
        XP -->|Manage| S3
    end
    subgraph "Observability (SRE)"
        PROM["Prometheus"]
        GRAF["Grafana"]
        ACT --> PROM
        PROM --> GRAF
    end
```

## 2. Capability Map
| Domain | Responsibility | Local Specialist |
| :--- | :--- | :--- |
| **Logic** | Spring Boot / Java 21 Specialist | `@specialist-java` |
| **Infra** | Terraform & HCL Modernization | `@specialist-terraform` |
| **Cloud** | AWS Foundation & IAM Sovereignty | `@specialist-aws` |
| **Orchestration** | K8s, Helm & OPA Governance | `@specialist-k8s` |

## 3. Development Workflow
### On-Demand Kubernetes Development (Skaffold)
```bash
# Local development with Postgres Operator
skaffold run -p local

# Cloud-parity development with MySQL
skaffold run -p mysql

# Start dev loop in an on-demand namespace
skaffold dev -n my-dev-namespace
```

## 4. Infrastructure & CI/CD
### Crossplane Composition Functions (v2)
This project uses **Crossplane Pipeline Mode** for high-precision resource orchestration. Compositions are located in `crossplane/compositions/` and support dynamic patching of:
- **Vertical Pod Scaling**: Automatic CPU/Memory limit adjustment via `dbSize`.
- **Secret Sovereignty**: Automated propagation of RDS credentials to application namespaces.
- **IRSA Identity**: Automated injection of IAM Role annotations for S3 access.

### Switching Providers
| Provider | Composition | Claim |
| :--- | :--- | :--- |
| `aws` | `crossplane/compositions/composition-aws.yaml` | `crossplane/claim-aws.yaml` |
| `gcp` | `crossplane/compositions/composition-gcp.yaml` | `crossplane/claim-gcp.yaml` |
| `local` (default) | `crossplane/compositions/composition-local.yaml` | `crossplane/claim-local.yaml` |

```bash
make crossplane-apply PROVIDER=gcp
make crossplane-delete PROVIDER=gcp    # deletes the resources the claim created, including databases
```
A claim picks its composition with `compositionSelector.matchLabels.provider`. The claims have different names, so move providers by deleting one and applying another rather than editing a live claim.

- **Terraform:** Located in `terraform/` for AWS deployment.
- **Helm:** Located in `helm/cloud-boot-app` for Kubernetes deployments.
- **Crossplane:** v2 Composite Resources for managed infrastructure.
- **Argo CD:** GitOps manifests for automated syncing.
- **Gatekeeper:** OPA policies for cluster security.

## 5. SRE & Operations
This project adheres to the Agentic SRE Protocol. See `runbooks/` for incident response guides and `terraform/core/sre-monitoring.tf` for the defined Golden Signals.

### 5.1 Running It
| Endpoint (port 8090, context `/cloud-boot-app`) | Access |
| :--- | :--- |
| `/actuator/health/liveness`, `/actuator/health/readiness` | Open; readiness includes the database |
| `/actuator/prometheus` | Login required |
| `/api/v1/data` | Login required |

- **Database:** `mysql` and `postgres` profiles read `DATABASE_HOST`, `DATABASE_NAME`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`. In Helm set `database.host` and `database.credentialsSecret.name`. Liquibase creates and upgrades the schema.
- **Login:** set `auth.existingSecret` to a Secret with keys `username` and `password`. Without it a random password is logged at start.
- **Network:** the chart's NetworkPolicy admits only the app's own pods; list ingress or monitoring namespaces in `networkPolicy.allowedNamespaces`.

### 5.2 Observability Prerequisites
- Set `serviceMonitor.enabled=true` only where the Prometheus Operator is installed (`monitoring.coreos.com/v1`). It needs `auth.existingSecret` to scrape.
