# Cronos ⏱ — Distributed Job Scheduler

A production-grade **Distributed Job Scheduler** built with Java 17, Spring Boot 3, and PostgreSQL.

## Features

| Feature | Implementation |
|---------|---------------|
| **Cron Jobs** | Spring `CronExpression` — 5 or 6-field syntax |
| **One-Time Jobs** | Exact `scheduledAt` timestamp |
| **Priority Queue** | 1 (highest) → 10 (lowest); jobs dispatched in priority order |
| **Multi-threaded Workers** | Configurable `ThreadPoolTaskExecutor` (default: 10 threads) |
| **Distributed Safety** | PostgreSQL `SELECT ... FOR UPDATE SKIP LOCKED` prevents double-execution |
| **Fault-Tolerant Retry** | Exponential backoff: `delay × 2^attempt`, configurable per job |
| **Heartbeat Monitoring** | Workers self-report every 10s; dead detection at 30s threshold |
| **Dead Worker Recovery** | Stuck `RUNNING` executions reset to `PENDING` automatically |
| **Shell Executor** | Runs OS commands with timeout, captures stdout/stderr |
| **REST API** | Full CRUD + pause/resume/trigger endpoints |
| **Dashboard UI** | Live dark-themed HTML dashboard at `http://localhost:8080` |

---

## Prerequisites

- **Java 17+**
- **Maven 3.8+**
- **PostgreSQL 14+**

---

## Quick Start

### 1. Create the database

```sql
CREATE DATABASE cronos;
-- or for tests:
CREATE DATABASE cronos_test;
```

### 2. Configure

Edit `src/main/resources/application.yml`:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/cronos
    username: postgres
    password: postgres  # ← change this
```

### 3. Build & Run

```bash
mvn clean install -DskipTests
mvn spring-boot:run
```

The app starts on **http://localhost:8080**.

---

## Dashboard

Visit **http://localhost:8080** for the live dashboard:

- 📊 **Dashboard** — Stats cards, recent executions
- ⚡ **Jobs** — Create, pause, resume, trigger, cancel jobs
- 📋 **Executions** — Full execution history with filters
- 🖥 **Workers** — All registered worker nodes + heartbeat age

---

## REST API

### Create a CRON Job

```bash
curl -X POST http://localhost:8080/api/v1/jobs \
  -H 'Content-Type: application/json' \
  -d '{
    "name": "Daily Cleanup",
    "jobType": "CRON",
    "cronExpression": "0 2 * * *",
    "command": "python /scripts/cleanup.py",
    "priority": 3,
    "maxRetries": 2,
    "retryDelaySec": 30,
    "timeoutSec": 120,
    "payload": {"env": "prod"}
  }'
```

### Create a ONE_TIME Job

```bash
curl -X POST http://localhost:8080/api/v1/jobs \
  -H 'Content-Type: application/json' \
  -d '{
    "name": "One-Time Migration",
    "jobType": "ONE_TIME",
    "scheduledAt": "2024-12-01T10:00:00Z",
    "command": "bash /scripts/migrate.sh",
    "priority": 1
  }'
```

### Other Endpoints

```
GET    /api/v1/jobs                  — List all jobs (paginated)
GET    /api/v1/jobs/{id}             — Get job details
PUT    /api/v1/jobs/{id}             — Update job
DELETE /api/v1/jobs/{id}             — Cancel job
POST   /api/v1/jobs/{id}/pause       — Pause job
POST   /api/v1/jobs/{id}/resume      — Resume job
POST   /api/v1/jobs/{id}/trigger     — Trigger immediate run

GET    /api/v1/executions            — List executions (paginated)
GET    /api/v1/executions/{id}       — Get execution details
GET    /api/v1/jobs/{id}/executions  — Job execution history

GET    /api/v1/workers               — List worker nodes
GET    /api/v1/workers/{id}          — Worker details
```

---

## Configuration Reference

```yaml
cronos:
  scheduler:
    poll-interval-ms: 5000     # How often to scan for due jobs
    max-jobs-per-poll: 50      # Max jobs dispatched per cycle
  worker:
    heartbeat-interval-ms: 10000   # Heartbeat frequency
    dead-threshold-seconds: 30     # Seconds without HB = dead
    thread-pool-size: 10           # Core worker threads
    thread-pool-max-size: 20       # Burst worker threads
    queue-capacity: 100            # In-memory dispatch buffer
```

---

## How It Works

```
Every 5 seconds (scheduler poll):
  1. Query jobs WHERE next_run_at <= NOW AND status = ACTIVE
  2. For each job: create a job_execution record (status=PENDING)
  3. Advance the job's next_run_at (CRON) or deactivate it (ONE_TIME)

Every 1 second (dispatcher):
  4. SELECT * FROM job_executions WHERE status=PENDING ORDER BY priority
     FOR UPDATE SKIP LOCKED   ← prevents double-pickup in distributed mode
  5. Submit to thread pool → JobExecutorTask runs the shell command
  6. On success: mark COMPLETED, update ONE_TIME job to COMPLETED
  7. On failure: exponential backoff retry, up to max_retries

Every 10 seconds (heartbeat):
  8. Each worker updates workers.last_heartbeat = NOW

Every 15 seconds (dead detector):
  9. Find workers with last_heartbeat < NOW - 30s → mark DEAD
  10. Reset their RUNNING executions → PENDING for re-pickup
```

---

## Running Multiple Nodes (Distributed Mode)

Start on two ports:

```bash
# Node 1
mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=8080"

# Node 2
mvn spring-boot:run -Dspring-boot.run.arguments="--server.port=8081"
```

Both nodes:
- Share the same PostgreSQL database
- Independently poll for due jobs
- Atomically claim executions (SKIP LOCKED = no double-execution)
- Monitor each other via heartbeat

---

## Project Structure

```
src/main/java/com/cronos/
├── CronosApplication.java
├── api/               ← REST controllers
├── config/            ← Thread pool, web config
├── domain/            ← JPA entities + enums
├── dto/               ← Request/Response DTOs
├── exception/         ← Exception classes + handler
├── executor/          ← Shell command executor with retry
├── repository/        ← Spring Data JPA repositories
├── scheduler/         ← Cron expression evaluator
└── service/           ← Business logic services

src/main/resources/
├── application.yml
├── db/migration/      ← Flyway SQL migrations
└── static/            ← Dashboard HTML/CSS/JS
```
