# LogWatch

Log analysis and monitoring for a set of services.
A Spring Boot API collects logs into Elasticsearch, detects error rates, error spikes and slow responses,
raises alerts, and shows everything on a Grafana dashboard that is ready at startup.

![Java 21](https://img.shields.io/badge/Java-21-orange?logo=openjdk&logoColor=white)
![Spring Boot 3](https://img.shields.io/badge/Spring%20Boot-3-6DB33F?logo=springboot&logoColor=white)
![Elasticsearch](https://img.shields.io/badge/Elasticsearch-8-005571?logo=elasticsearch&logoColor=white)
![Grafana](https://img.shields.io/badge/Grafana-13-F46800?logo=grafana&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)

![LogWatch dashboard in Grafana](docs/screenshots/dashboard.png)

## Features

- Log ingestion, one by one or in batches, with input validation
- Daily Elasticsearch indices (`logs-yyyy.MM.dd`) with an explicit mapping
- Search by service, level, period and full text, with pagination
- Statistics per level and per service
- Alert rules for error rate, error spikes and slow responses, without duplicate alerts, resolved automatically
- Alert acknowledgement and optional webhook notification
- Grafana data sources and dashboard provisioned from files
- Fake log generator simulating four services, with a 24-hour history

## Architecture

```mermaid
flowchart LR
    S["Simulated services<br/>auth, payment, order, notification"] -->|logs| API
    C[HTTP clients] -->|REST| API
    subgraph Backend["Spring Boot API"]
        API[Ingestion and search]
        AE[Alert engine<br/>every 30 s]
        N[Notification service]
        AE --> N
    end
    API -->|index and query| ES[(Elasticsearch<br/>logs-* and alerts)]
    AE -->|aggregations and alerts| ES
    ES --> G[Grafana dashboard]
    N -.->|optional| W[Webhook]
```

## Tech stack

| Part | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.5 (Web, Validation, Actuator, Data Elasticsearch), Lombok, Maven |
| Storage and search | Elasticsearch 8.19 |
| Dashboards | Grafana 13 |
| Runtime | Docker Compose |
| Tests | JUnit 5, MockMvc, Testcontainers |

## Prerequisites

- Docker Desktop (or Docker Engine with Compose), enough to run the whole stack
- Java 21 and Maven, only to develop or run the tests

## Installation and startup

```bash
git clone https://github.com/amineczx/logwatch.git
cd logwatch
cp .env.example .env
docker compose up -d --build
```

| Service | Address |
|---|---|
| API | http://localhost:8080 |
| Grafana dashboard | http://localhost:3000/d/logwatch (`admin` / `admin`) |
| Elasticsearch | http://localhost:9200 |

Ports, versions, memory limit, Grafana credentials and the webhook URL are set in `.env`.

With the default `dev` profile, the generator sends a few fake logs per second and seeds 2,000 logs over the
last 24 hours when there is no history. Set `SPRING_PROFILES_ACTIVE=default` in `.env` to turn it off.

This setup is meant for local development: Elasticsearch security is disabled, the API has no authentication,
and ports are only bound to `127.0.0.1`.

Stop with `docker compose down`, or `docker compose down -v` to also delete the data.

### Running the backend outside Docker

```bash
docker compose up -d elasticsearch
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

## API

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/health` | Service status |
| `POST` | `/api/logs` | Ingest one log |
| `POST` | `/api/logs/batch` | Ingest up to 1,000 logs |
| `GET` | `/api/logs` | Search logs, newest first: `service`, `level`, `from`, `to`, `q`, `page`, `size` (max 200) |
| `GET` | `/api/stats` | Counts per level and service: `from`, `to` (last 24 hours by default) |
| `GET` | `/api/alerts` | List alerts: `status` (`ACTIVE`, `ACKNOWLEDGED`, `RESOLVED`), `service` |
| `POST` | `/api/alerts/{id}/acknowledge` | Acknowledge an open alert |

A log has a `service`, a `level` (`DEBUG`, `INFO`, `WARN`, `ERROR`) and a `message`.
`timestamp` (reception time by default), `traceId`, `host` and `durationMs` are optional.

```bash
# Ingest one log
curl -X POST http://localhost:8080/api/logs \
  -H 'Content-Type: application/json' \
  -d '{"service":"payment-service","level":"ERROR","message":"Payment failed: card declined","durationMs":1200}'

# Ingest a batch
curl -X POST http://localhost:8080/api/logs/batch \
  -H 'Content-Type: application/json' \
  -d '[{"service":"order-service","level":"INFO","message":"Order created"},
       {"service":"auth-service","level":"WARN","message":"Token close to expiry"}]'

# Search errors containing "timeout"
curl 'http://localhost:8080/api/logs?service=payment-service&level=ERROR&q=timeout&size=10'

# Statistics over a period
curl 'http://localhost:8080/api/stats?from=2026-01-01T00:00:00Z&to=2026-12-31T23:59:59Z'

# Active alerts, then acknowledge one
curl 'http://localhost:8080/api/alerts?status=ACTIVE'
curl -X POST http://localhost:8080/api/alerts/<id>/acknowledge
```

## Alert rules

Rules are evaluated every 30 seconds for each service.

| Rule | Condition | Severity |
|---|---|---|
| `ERROR_RATE` | More than 10% of logs are errors over 5 minutes (at least 20 logs) | `WARNING` |
| `ERROR_SPIKE` | More than 20 errors in 1 minute | `CRITICAL` |
| `SLOW_RESPONSE` | Average `durationMs` above 800 ms over 5 minutes (at least 20 timed logs) | `WARNING` |

An alert is opened once and stays open (`ACTIVE` or `ACKNOWLEDGED`) until its condition disappears,
then becomes `RESOLVED`.

Thresholds and windows are in [`application.yml`](backend/src/main/resources/application.yml):

```yaml
logwatch:
  alerts:
    interval: 30s
    error-rate:
      threshold: 0.10
      window: 5m
      min-logs: 20
    error-spike:
      max-errors: 20
      window: 1m
    slow-response:
      threshold-ms: 800
      window: 5m
      min-logs: 20
```

Rebuild after a change with `docker compose up -d --build`.

Every alert change is written to the backend logs. To also receive it as a JSON `POST`, set
`LOGWATCH_WEBHOOK_URL` in `.env` (disabled by default).

To trigger alerts on demand, send a burst of errors:

```bash
for i in $(seq 1 60); do
  curl -s -o /dev/null -X POST http://localhost:8080/api/logs \
    -H 'Content-Type: application/json' \
    -d '{"service":"payment-service","level":"ERROR","message":"Payment provider timeout","durationMs":5000}'
done
```

## Tests

```bash
cd backend
mvn test
```

The tests cover validation, the log generator, the alert rules and the anti-duplicate logic. The integration
test starts Elasticsearch with Testcontainers and is skipped when Docker is not available.

## Project structure

```
logwatch/
├── backend/
│   ├── Dockerfile
│   └── src/
│       ├── main/java/ma/amine/logwatch/
│       │   ├── alert/       # rules, alert lifecycle, notifications
│       │   ├── generator/   # fake logs and history
│       │   ├── log/         # model, indexing, search, statistics
│       │   └── web/         # REST controllers
│       ├── main/resources/  # configuration
│       └── test/
├── grafana/provisioning/    # data sources and dashboard
├── docs/screenshots/
├── docker-compose.yml
└── .env.example
```

## Screenshots

### Error rate per service
![Error rate per service](docs/screenshots/error-rate.png)

### Active alerts
![Active alerts](docs/screenshots/active-alerts.png)

### Statistics API
![Response of GET /api/stats](docs/screenshots/api-stats.png)

### Alerts API
![Response of GET /api/alerts](docs/screenshots/api-alerts.png)

## Author

Mohamed Amine Bahadi, [github.com/amineczx](https://github.com/amineczx)

## License

[MIT](LICENSE)
