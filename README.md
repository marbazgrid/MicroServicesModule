# DevBoard Microservices

A complete microservices project covering all Module 8 requirements for the Java Internship program.

---

## Architecture Overview

```
                        ┌─────────────────────────────────────────────────────┐
                        │              OBSERVABILITY STACK                     │
                        │  Zipkin (traces) | Prometheus+Grafana (metrics)      │
                        │  Elasticsearch + Logstash + Kibana (logs)            │
                        └─────────────────────────────────────────────────────┘
                                             ▲ (metrics/traces/logs)
                                             │
[Client] ──────────► API Gateway (:8080) ────┼──────────────────────────────────
                          │ (JWT validation,  │           Eureka Server (:8761)
                          │  routing,         │           (Service Discovery)
                          │  CORS)            │               ▲
                          │                  │               │ (register/discover)
             ─────────────┴──────────────    │               │
             │                        │     │               │
         user-service              task-service             │
         (:8081, :8083)             (:8082)                 │
         (auth, CRUD)         (CRUD + calls ──────────────► │
         JWT generation        user-service via             │
         BCrypt passwords       LoadBalancer +              │
                                CircuitBreaker)             │
```

---

## Features by Module 8 Requirement

| Requirement | Implementation |
|---|---|
| Submodules Integration | `task-service` → `user-service` via HTTP (validates assignees) |
| Synchronous Communication | `@LoadBalanced RestTemplate` (Spring Cloud LoadBalancer) |
| Service Discovery | Netflix Eureka Server + Eureka Client in all services |
| Load Balancing | Spring Cloud LoadBalancer, 2 user-service instances demo |
| API Gateway | Spring Cloud Gateway with JWT validation filter |
| Circuit Breaker (Resilience) | Resilience4J Circuit Breaker in task-service |
| Retry | Resilience4J Retry (3 attempts, 1s wait) |
| Web Security | Spring Security 6 + JWT (jjwt 0.12) + RBAC |
| Role-Based Access | USER / ADMIN roles with `@PreAuthorize` |
| App-Specific Access | Task owner OR admin can update/delete (not others) |
| Service-to-Service Auth | JWT token forwarded from task-service → user-service |
| Logs | Logback → Logstash → Elasticsearch → Kibana (ELK) |
| Metrics | Spring Actuator + Prometheus + Grafana dashboard |
| Traces | Micrometer Brave → Zipkin distributed tracing |
| Hosts Configurable | All service URLs via env vars / `application.yml` |
| Docker Compose | Full stack including all 4 services + all infra |

---

## Quick Start

### Run locally (without Docker)

**Start services in order:**

1. Start Eureka Server:
```bash
cd eureka-server && mvn spring-boot:run
```

2. Start user-service:
```bash
cd user-service && mvn spring-boot:run
```

3. Start task-service:
```bash
cd task-service && mvn spring-boot:run
```

4. Start api-gateway:
```bash
cd api-gateway && mvn spring-boot:run
```

### Run everything with Docker

```bash
# Build and start all services + infra
docker-compose up --build

# Start only infrastructure (ELK, Zipkin, Prometheus, Grafana)
docker-compose up zipkin prometheus grafana elasticsearch logstash kibana

# Scale user-service to demonstrate load balancing
docker-compose up --scale user-service=3
```

---

## Service Ports

| Service | Port | URL |
|---|---|---|
| API Gateway | 8080 | http://localhost:8080 |
| user-service | 8081 | http://localhost:8081 |
| user-service (2nd instance) | 8083 | http://localhost:8083 |
| task-service | 8082 | http://localhost:8082 |
| Eureka Dashboard | 8761 | http://localhost:8761 |
| Zipkin UI | 9411 | http://localhost:9411 |
| Prometheus UI | 9090 | http://localhost:9090 |
| Grafana UI | 3000 | http://localhost:3000 (admin/admin) |
| Kibana UI | 5601 | http://localhost:5601 |
| Elasticsearch | 9200 | http://localhost:9200 |

---

## API Reference

All requests go through the API Gateway at `http://localhost:8080`.

### Authentication

#### Register
```http
POST /api/auth/register
Content-Type: application/json

{
  "username": "alice",
  "email": "alice@example.com",
  "password": "alice123"
}
```

#### Login
```http
POST /api/auth/login
Content-Type: application/json

{
  "username": "admin",
  "password": "admin123"
}
```
Response:
```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "username": "admin",
  "role": "ADMIN",
  "expiresIn": 86400000
}
```

### Users (require JWT)

```http
GET    /api/users         # ADMIN only - list all users
GET    /api/users/{id}    # Any authenticated user
DELETE /api/users/{id}    # ADMIN only
```

### Tasks (require JWT)

```http
GET    /api/tasks           # List all tasks (paginated)
GET    /api/tasks/my        # My tasks only
GET    /api/tasks/{id}      # Get task by ID
POST   /api/tasks           # Create task (validates assigneeId via user-service)
PUT    /api/tasks/{id}      # Update (owner or ADMIN only)
DELETE /api/tasks/{id}      # Delete (owner or ADMIN only)
```

**Create Task example:**
```http
POST /api/tasks
Authorization: Bearer <token>
Content-Type: application/json

{
  "title": "Fix login bug",
  "description": "Users can't login with special chars",
  "status": "TODO",
  "priority": "HIGH",
  "assigneeId": 2
}
```

**Pagination parameters:**
```
?page=0&size=10&sort=createdAt,desc
```

---

## Pre-seeded Users

| Username | Password | Role |
|---|---|---|
| admin | admin123 | ADMIN |
| john | john123 | USER |

---

## Security Design

### JWT Flow
```
1. POST /api/auth/login  →  user-service generates JWT with username + role claim
2. Client stores JWT
3. Client sends: Authorization: Bearer <jwt>  on every request
4. API Gateway validates JWT, injects X-Username + X-Role headers
5. Downstream services (task-service) extract user identity from JWT directly
```

### RBAC Rules (task-service)
```
GET  /api/tasks/**     → USER, ADMIN
POST /api/tasks        → USER, ADMIN
PUT  /api/tasks/{id}   → owner (createdBy == username) OR ADMIN
DELETE /api/tasks/{id} → owner (createdBy == username) OR ADMIN
```

---

## Circuit Breaker Demo

The task-service wraps all calls to user-service with Resilience4J:

1. **Check circuit breaker state:** `GET http://localhost:8082/actuator/health`
2. **Stop user-service** to trigger failures
3. **Send requests** to task-service — circuit opens after 50% failure rate
4. **Observe fallback** — task creation fails gracefully with "Assignee not found"
5. **Restart user-service** — circuit transitions to HALF_OPEN, then CLOSED

View circuit breaker metrics:
```
http://localhost:8082/actuator/circuitbreakers
http://localhost:8082/actuator/circuitbreakerevents
```

---

## Load Balancing Demo

1. Start 2 user-service instances (already in docker-compose as `user-service` and `user-service-2`)
2. Check Eureka dashboard: `http://localhost:8761` — you'll see 2 instances of `USER-SERVICE`
3. Send repeated GET requests to `/api/users/1` via gateway
4. Watch the access logs — requests alternate between instances (Round Robin default)

---

## Observability

### Traces (Zipkin)
1. Make some API calls
2. Open `http://localhost:9411`
3. Search by service name (e.g., `task-service`)
4. Click a trace to see the full request chain: gateway → task-service → user-service

### Metrics (Grafana)
1. Open `http://localhost:3000` (admin/admin)
2. Navigate to **Dashboards → DevBoard Microservices Dashboard**
3. View: request rate, response times (p99), error rate, JVM memory, CPU, circuit breaker state

### Logs (Kibana)
1. Open `http://localhost:5601`
2. Go to **Discover**
3. Create index pattern: `devboard-logs-*`
4. Filter by `app` field to isolate logs from a specific service
5. Filter by `level: ERROR` to find errors

---

## Key Design Decisions

- **JWT shared secret** — Both user-service and task-service use the same `JWT_SECRET` env var to sign/verify tokens. In production this would be RSA asymmetric keys.
- **H2 in-memory DB** — For demo simplicity. Replace with PostgreSQL for production by swapping the datasource config.
- **Circuit Breaker fallback** — When user-service is down, task creation fails with a clear error. Listing tasks still works (assignee username just won't be populated).
- **Service-to-service auth** — task-service forwards the user's JWT when calling user-service (`Authorization: Bearer <token>`), rather than using a separate service account.
