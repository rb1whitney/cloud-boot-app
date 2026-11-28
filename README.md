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

- **Terraform:** Located in `terraform/` for AWS deployment.
- **Helm:** Located in `helm/cloud-boot-app` for Kubernetes deployments.
- **Crossplane:** v2 Composite Resources for managed infrastructure.
- **Argo CD:** GitOps manifests for automated syncing.
- **Gatekeeper:** OPA policies for cluster security.

## 5. SRE & Operations
This project adheres to the Agentic SRE Protocol. See `runbooks/` for incident response guides and `terraform/core/sre-monitoring.tf` for the defined Golden Signals.

### 5.1 Observability Prerequisites
- **Prometheus Operator**: This project requires the Prometheus Operator to be installed in the cluster. The `ServiceMonitor` resource in the Helm chart depends on the `monitoring.coreos.com/v1` API group.
- **Metrics Scraping**: Prometheus must be configured to discover `ServiceMonitor` resources in the application namespace. Ensure the Prometheus instance has the necessary RBAC permissions and label selectors configured.
