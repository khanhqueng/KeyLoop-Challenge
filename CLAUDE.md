# Keyloop Service Scheduler — Claude Code Instructions

## Project Overview
Modular monolith Spring Boot appointment scheduler for automotive dealerships.
Prevents double-booking via slot chunking + DB primary key constraints.

## Tech Stack
- Java 17, Spring Boot 3.4.5, Spring Data JPA, MySQL 8.0, Flyway, Gradle
- Frontend: Vanilla HTML/CSS/JS served from `src/main/resources/static/`
- Docker image: `quangkhanh288/keyloop-scheduler:latest`

## Package Structure
Base package: `com.keyloop.scheduler`
```
modules/booking/      — BookingController, BookingService, DTOs
modules/scheduling/   — SlotService, AvailabilityService, BaySlot, TechnicianSlot
modules/dealership/   — Dealership, ServiceBay, Technician, Skill, ServiceType
modules/customer/     — Customer, Vehicle
modules/appointment/  — Appointment entity + repository
shared/exception/     — GlobalExceptionHandler, custom exceptions
shared/config/        — SwaggerConfig
```

## Key Design Decisions
- Slot entities (`BaySlot`, `TechnicianSlot`) implement `Persistable<>.isNew() = true` to force INSERT (never merge). This is critical — do NOT change this.
- Composite PKs on slot tables are the concurrency safety mechanism. Never add `@GeneratedValue` to these.
- User explicitly selects bay + technician (not auto-assigned).

## Build & Test Commands
```bash
./gradlew compileJava                                    # Compile
./gradlew test --tests "com.keyloop.scheduler.unit.*"    # Unit tests
./gradlew test --tests "com.keyloop.scheduler.integration.*"  # Integration (needs Docker)
./gradlew bootRun                                        # Run locally (needs MySQL on 3306)
docker compose -f docker-compose.demo.yml up -d          # Run via Docker
```

## Database
- Flyway migrations in `src/main/resources/db/migration/`
- `V1__create_schema.sql` — all tables
- `V2__seed_data.sql` — reference + demo data
- Local password: `secret` (matches docker-compose)

## Conventions
- DTOs in `dto/` packages, never expose entities directly from controllers (except supporting CRUD endpoints)
- `@Transactional` on service methods, `readOnly = true` for queries
- Exceptions: `ResourceNotFoundException` → 404, `NoAvailabilityException` → 422, `BookingConflictException` → 409
- REST base path: `/api/v1`
