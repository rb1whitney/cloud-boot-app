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
### Build, test and run
Needs Java 21 or newer and Maven.
```bash
mvn test                 # unit and integration tests (in-memory H2)
make lint                # the checks CI runs
mvn package -DskipTests
SPRING_PROFILES_ACTIVE=h2 SPRING_SECURITY_USER_PASSWORD=<password> java -jar target/cloud-boot-app.war
```
```bash
B=http://localhost:8090/cloud-boot-app
curl $B/actuator/health/readiness
curl -u user:<password> -H 'Content-Type: application/json' -d '{"name":"first","description":"example"}' $B/api/v1/data
curl -u user:<password> "$B/api/v1/data?page=0&size=5"
```
`h2` keeps data in memory only, so it must be asked for by name. The default profile is `postgres`, which needs `DATABASE_HOST`; without it the app stops at startup. For PostgreSQL or MySQL set `SPRING_PROFILES_ACTIVE=postgres` or `mysql`, plus `DATABASE_HOST`, `DATABASE_NAME` (default `cloud_boot_db`), `DATABASE_USERNAME` and `DATABASE_PASSWORD`.

### Container and Helm
```bash
podman build -t <registry>/cloud-boot-app:<tag> . && podman push <registry>/cloud-boot-app:<tag>
kubectl create namespace cloud-boot-app
kubectl -n cloud-boot-app create secret generic app-db --from-literal=username=<user> --from-literal=password=<password>
kubectl -n cloud-boot-app create secret generic app-login --from-literal=username=<user> --from-literal=password=<password>
helm upgrade --install cloud-boot-app helm/cloud-boot-app -n cloud-boot-app \
  --set image.repository=<registry>/cloud-boot-app --set image.tag=<tag> \
  --set env.spring_profiles_active=postgres --set database.host=<db-host> \
  --set database.credentialsSecret.name=app-db --set auth.existingSecret=app-login
helm test cloud-boot-app -n cloud-boot-app
```
> The chart has been linted and rendered, and the image run locally with the pod's restrictions. It has not yet been installed on a cluster.

### On-Demand Kubernetes Development (Skaffold)
```bash
# Local development with Postgres Operator
skaffold run -p local

# Against a provisioned PostgreSQL instance (RDS or Cloud SQL)
DATABASE_HOST=<instance address> DATABASE_SECRET=<secret with username and password> skaffold run -p cloud

# Start dev loop in an on-demand namespace
skaffold dev -n my-dev-namespace
```

## 4. Infrastructure & CI/CD
### Crossplane Composition Functions (v2)
This project uses **Crossplane Pipeline Mode**. Compositions are in `crossplane/compositions/` and map claim parameters:
- `dbSize`: database instance class or tier, and the application's memory request and limit (not CPU).
- `dbEngine`, `dbVersion` (AWS): engine, JDBC URL and Spring profile. The default is PostgreSQL 17; for `mysql` set a MySQL `dbVersion` too.
- Database credentials reach the application through a Secret.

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

#### Prerequisites per provider
`make crossplane-apply` does not install these. Crossplane, `function-patch-and-transform` and the Helm provider are needed everywhere, and chart `0.2.0` must be published to the registry named in the compositions.

| Provider | Also needs | Secret to create first |
| :--- | :--- | :--- |
| `aws` | AWS S3 and RDS providers; network access from the cluster to RDS (not set up here) | `rds-master-password` (key `password`) in `crossplane-system` |
| `gcp` | GCP Storage and SQL providers; network access from the cluster to Cloud SQL (not set up here). PostgreSQL 15 only | `cloudsql-app-credentials` (`username` = `cloudbootapp`, `password`) in `cloud-boot-app` |
| `local` | Kubernetes provider, Zalando Postgres Operator | none: the operator creates it |

> The compositions have not yet been run against a live Crossplane installation. The AWS and GCP fleet does not use them: its databases are made by Terraform in [managed-cloud-infra](https://github.com/rb1whitney/managed-cloud-infra).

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
