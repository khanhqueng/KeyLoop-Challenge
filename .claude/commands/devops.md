# DevOps Skill — Keyloop Scheduler

## Docker Setup
- Image: `quangkhanh288/keyloop-scheduler:latest`
- Dockerfile: multi-stage build (eclipse-temurin:17-jdk → eclipse-temurin:17-jre)
- NOT alpine (doesn't work on ARM/Apple Silicon)

## Compose Files
- `docker-compose.yml` — local dev (builds from source, includes Redis)
- `docker-compose.demo.yml` — demo (pulls from Docker Hub, no Redis, explicit network)

## Building & Pushing
```bash
docker build -t quangkhanh288/keyloop-scheduler:latest .
docker push quangkhanh288/keyloop-scheduler:latest
```

## Network
- `docker-compose.demo.yml` uses explicit `scheduler-net` bridge network
- Service names (`mysql`, `app`) are DNS hostnames within the network
- Without explicit network, containers may fail to resolve each other

## Environment Variables (Override application.yaml)
```
SPRING_DATASOURCE_URL=jdbc:mysql://mysql:3306/scheduler?useSSL=false&allowPublicKeyRetrieval=true
SPRING_DATASOURCE_USERNAME=root
SPRING_DATASOURCE_PASSWORD=secret
SPRING_DATA_REDIS_HOST=none
SPRING_AUTOCONFIGURE_EXCLUDE=org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration
```

## MySQL Container
- Image: mysql:8.0
- Database: `scheduler` (created via MYSQL_DATABASE env)
- Password: `secret`
- Health check: `mysqladmin ping` (compose waits for healthy before starting app)
- Volume: `mysql_data` for persistence

## Demo Script
- `run-demo.sh` — pulls images, starts compose, polls until app is ready, prints URLs
- Polls `http://localhost:8080/api-docs` to detect readiness

## Ports
- 8080: Spring Boot app
- 3306: MySQL
- 6379: Redis (dev only)

## Rebuilding After Code Changes
1. `./gradlew bootJar`
2. `docker build -t quangkhanh288/keyloop-scheduler:latest .`
3. `docker push quangkhanh288/keyloop-scheduler:latest`
4. `docker compose -f docker-compose.demo.yml down && docker compose -f docker-compose.demo.yml up -d`

## Testcontainers (Integration Tests)
- Uses `MySQLContainer("mysql:8.0")` — spins up real MySQL per test class
- Redis excluded via `SPRING_AUTOCONFIGURE_EXCLUDE` in `@DynamicPropertySource`
- No need for running Docker Compose during tests — Testcontainers manages its own containers