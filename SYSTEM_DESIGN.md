# System Design Document
## Scenario A: The Unified Service Scheduler

---

## 1. Architecture Overview

The system is implemented as a **modular monolith** — a single deployable Spring Boot application with clear internal module boundaries. This architecture was chosen over microservices because the booking transaction must atomically write to `appointments`, `bay_slots`, and `technician_slots` tables. Splitting these across services would require distributed transactions (e.g., Saga pattern) — unnecessary complexity for a single-dealership scheduling domain.

### Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────┐
│                        Client (Browser)                             │
│                    Static SPA (HTML/CSS/JS)                         │
│              served from Spring Boot /static                        │
└──────────────────────────┬──────────────────────────────────────────┘
                           │ HTTP (REST JSON)
                           ▼
┌─────────────────────────────────────────────────────────────────────┐
│                     Spring Boot Application                         │
│                                                                     │
│  ┌─────────────┐  ┌──────────────┐  ┌────────────┐  ┌───────────┐ │
│  │   Booking    │  │  Scheduling  │  │ Dealership │  │ Customer  │ │
│  │   Module     │  │   Module     │  │  Module    │  │  Module   │ │
│  │             │  │              │  │            │  │           │ │
│  │ Controller  │  │ SlotService  │  │ Controller │  │ Controller│ │
│  │ BookingSvc  │──▶ Avail.Svc   │  │ Services   │  │ Services  │ │
│  │ DTOs        │  │ Repositories │  │ Repos      │  │ Repos     │ │
│  └──────┬──────┘  └──────┬───────┘  └─────┬──────┘  └─────┬─────┘ │
│         │                │                │               │        │
│  ┌──────┴────────────────┴────────────────┴───────────────┴─────┐  │
│  │                    Shared Layer                               │  │
│  │     GlobalExceptionHandler · ErrorResponse · SwaggerConfig    │  │
│  └──────────────────────────┬────────────────────────────────────┘  │
│                             │                                       │
│  ┌──────────────────────────┴────────────────────────────────────┐  │
│  │                     Spring Data JPA                           │  │
│  │                  Hibernate + HikariCP                         │  │
│  └──────────────────────────┬────────────────────────────────────┘  │
│                             │                                       │
│  ┌──────────────────────────┴────────────────────────────────────┐  │
│  │                      Flyway Migrations                        │  │
│  │              V1__create_schema · V2__seed_data                │  │
│  └──────────────────────────┬────────────────────────────────────┘  │
└─────────────────────────────┼───────────────────────────────────────┘
                              │ JDBC
                              ▼
                    ┌───────────────────┐
                    │   MySQL 8.0       │
                    │   (InnoDB)        │
                    │                   │
                    │  appointments     │
                    │  bay_slots    ◄───┼── PK = unique constraint
                    │  technician_slots │     (concurrency safety)
                    │  customers        │
                    │  vehicles         │
                    │  dealerships      │
                    │  service_bays     │
                    │  technicians      │
                    │  skills           │
                    │  service_types    │
                    └───────────────────┘
```

---

## 2. Component Descriptions

### Modules

| Module | Responsibility |
|---|---|
| **Booking** | Core domain. Orchestrates the full booking workflow: validates entities, delegates slot insertion, handles conflicts. Exposes `POST /appointments`, `GET /appointments/{id}`, `DELETE /appointments/{id}`, `GET /appointments/availability`. |
| **Scheduling** | Slot calculation and availability checking. `SlotService` chunks service durations into 30-minute slots. `AvailabilityService` queries `bay_slots` and `technician_slots` to find free resources. |
| **Dealership** | Manages dealerships, service bays, technicians, skills, and service types. Provides CRUD endpoints and repository queries for qualified technician lookups. |
| **Customer** | Manages customers and vehicles. Provides CRUD endpoints for customer/vehicle registration. |
| **Appointment** | Entity and repository only. The `Appointment` entity is the persistent record; its lifecycle is managed by the Booking module. |
| **Shared** | Cross-cutting concerns: `GlobalExceptionHandler` (maps exceptions to HTTP status codes), `ErrorResponse` DTO, `SwaggerConfig` for OpenAPI docs. |

### Infrastructure

| Component | Role |
|---|---|
| **MySQL 8.0 (InnoDB)** | Persistent storage. InnoDB is required for transactional integrity and foreign key constraints. |
| **Flyway** | Version-controlled schema migrations. `V1` creates all tables; `V2` seeds reference data. |
| **Docker Compose** | Single-command startup for MySQL, Redis, and the application. |
| **Springdoc OpenAPI** | Auto-generated Swagger UI at `/swagger-ui.html` for API exploration. |

---

## 3. Data Flow

### Booking Flow (Happy Path)

```
1. User selects service type, date → Frontend calls GET /appointments/availability
2. Backend scans 08:00–17:00 in 30-min windows, queries bay_slots + technician_slots
3. Returns available time slots with free bays and qualified technicians (names + IDs)
4. User picks a time slot, selects a specific bay and technician
5. User submits → Frontend calls POST /appointments with bayId + technicianId
6. Backend (inside @Transactional):
   a. Validates customer, vehicle, service type, bay, technician exist
   b. Calculates slot times via SlotService
   c. INSERTs Appointment record
   d. INSERTs bay_slots rows (one per 30-min chunk)
   e. INSERTs technician_slots rows (one per 30-min chunk)
   f. If any INSERT hits PK violation → DataIntegrityViolationException
      → entire transaction rolls back → HTTP 409 returned
7. On success → HTTP 201 with appointment details
```

### Cancellation Flow

```
1. User calls DELETE /appointments/{id}
2. Backend sets appointment.status = 'CANCELLED'
3. Deletes all bay_slots and technician_slots rows for that appointment
4. The freed slots become available for new bookings
```

---

## 4. Concurrency Strategy — The Core Design Decision

### The Problem

Two concurrent booking requests for the same bay + time window must not both succeed. Standard optimistic locking doesn't apply (we're inserting new records, not updating existing ones). `REPEATABLE READ` isolation doesn't prevent phantom inserts.

### The Solution: Slot Chunking + Primary Key Constraint

Each service duration is chunked into 30-minute slot rows. The `bay_slots` and `technician_slots` tables use composite primary keys as the unique constraint:

```sql
-- bay_slots
PRIMARY KEY (bay_id, slot_date, slot_time)

-- technician_slots
PRIMARY KEY (technician_id, slot_date, slot_time)
```

**Example — 60-minute Oil Change at 14:00:**

```
Slot rows inserted into bay_slots:
  (bay_id=1, date=2025-06-15, time=14:00)
  (bay_id=1, date=2025-06-15, time=14:30)

If a concurrent request tries the same bay at 14:30:
  → PK violation on (1, 2025-06-15, 14:30)
  → Transaction rollback
  → HTTP 409 Conflict
```

### Critical Implementation Detail: JPA `Persistable` Interface

A subtle but critical bug was discovered during testing: JPA's default `save()` behavior checks `isNew()` to decide between `INSERT` and `UPDATE (merge)`. With `@IdClass` (composite PK), the ID fields are always populated, so Hibernate defaults to merge — doing a `SELECT` then `UPDATE`, silently overwriting existing slot rows instead of triggering the constraint.

**Fix:** Both `BaySlot` and `TechnicianSlot` implement `Persistable<>` and override `isNew()` to always return `true`, forcing Hibernate to always execute `INSERT`. This ensures the database PK constraint fires on duplicates.

### Why Not Distributed Locks?

Distributed locks (e.g., Redis Redlock) add infrastructure complexity, TTL edge cases, and deadlock risk. The DB constraint approach pushes correctness to the data layer where it cannot be bypassed by application bugs. Distributed locks can be added as an optimization layer in multi-region deployments.

---

## 5. Technology Choices

| Layer | Technology | Justification |
|---|---|---|
| Language | Java 17 | LTS, modern features (records, sealed classes), broad ecosystem |
| Framework | Spring Boot 3.4.5 | Industry standard, mature dependency injection, transaction management |
| ORM | Spring Data JPA + Hibernate | Clean entity mapping, repository pattern, `@Transactional` support |
| Database | MySQL 8.0 (InnoDB) | ACID transactions, foreign keys, proven at scale |
| Migrations | Flyway | Version-controlled schema evolution, production-grade |
| API Docs | Springdoc OpenAPI 2.x | Auto-generated Swagger UI from annotations |
| Build | Gradle | Fast incremental builds, flexible dependency management |
| Testing | JUnit 5 + Mockito + Testcontainers | Unit tests with mocks; integration tests against real MySQL |
| Containers | Docker + Docker Compose | Single-command environment setup |
| Frontend | Vanilla HTML/CSS/JS | Zero build complexity, served as static resources from Spring Boot |

---

## 6. Database Schema

### Entity-Relationship Overview

```
customers 1──* vehicles
dealerships 1──* service_bays
dealerships 1──* technicians
technicians *──* skills          (via technician_skills)
service_types *──* skills        (via service_type_skills)

appointments *──1 customers
appointments *──1 vehicles
appointments *──1 dealerships
appointments *──1 service_types
appointments *──1 service_bays
appointments *──1 technicians

bay_slots *──1 service_bays       (PK: bay_id + slot_date + slot_time)
bay_slots *──1 appointments
technician_slots *──1 technicians (PK: technician_id + slot_date + slot_time)
technician_slots *──1 appointments
```

### Why Two Slot Tables?

Bay and technician are independent resources. A bay can be free while the assigned technician is busy, or a technician can be free while all bays are full. Both must be checked and protected independently.

---

## 7. API Contract

Base URL: `/api/v1`

| Method | Endpoint | Description | Responses |
|---|---|---|---|
| `POST` | `/appointments` | Book an appointment (user selects bay + technician) | 201, 404, 409, 422 |
| `GET` | `/appointments/{id}` | Get appointment details | 200, 404 |
| `DELETE` | `/appointments/{id}` | Cancel appointment (frees slots) | 204, 404 |
| `GET` | `/appointments/availability` | Check available slots for a date | 200 |
| `GET` | `/customers` | List all customers | 200 |
| `POST` | `/customers` | Create customer | 201 |
| `GET` | `/customers/{id}` | Get customer details | 200, 404 |
| `GET` | `/customers/{id}/vehicles` | List customer's vehicles | 200 |
| `POST` | `/customers/{id}/vehicles` | Add vehicle to customer | 201 |
| `GET` | `/dealerships` | List dealerships | 200 |
| `POST` | `/dealerships` | Create dealership | 201 |
| `GET` | `/dealerships/{id}/bays` | List service bays | 200 |
| `GET` | `/dealerships/{id}/technicians` | List technicians with skills | 200 |
| `GET` | `/service-types` | List service types | 200 |

---

## 8. Observability Strategy

### Current Implementation

| Aspect | Implementation |
|---|---|
| **Logging** | SLF4J + Logback (Spring Boot default). `com.keyloop.scheduler` set to `DEBUG`. `org.springframework.transaction` set to `DEBUG` to trace transaction boundaries — critical for verifying the concurrency design. |
| **API Documentation** | Springdoc OpenAPI auto-generates a live Swagger UI at `/swagger-ui.html`, serving as both documentation and a testing harness. |
| **Error Responses** | Structured `ErrorResponse` JSON with `error` code and `message` for all error cases (400, 404, 409, 422). |
| **Health Checks** | MySQL container health check via `mysqladmin ping` in Docker Compose. |

### Production Enhancements (Future)

| Aspect | Approach |
|---|---|
| **Metrics** | Spring Boot Actuator + Micrometer → Prometheus. Key metrics: booking success/conflict rate, availability query latency, DB connection pool utilization. |
| **Distributed Tracing** | OpenTelemetry SDK → Jaeger/Zipkin. Trace booking requests across service layers to identify bottlenecks. |
| **Alerting** | Alert on elevated 409 conflict rates (may indicate capacity issues) and on DB connection pool exhaustion. |
| **Structured Logging** | JSON log format with correlation IDs for request tracing across log aggregation (ELK/Loki). |

---

## 9. Scalability & Future Considerations

| Concern | Current State | Future Enhancement |
|---|---|---|
| **Horizontal Scaling** | Single instance | Multiple app instances behind a load balancer. The DB constraint ensures correctness regardless of instance count. |
| **Caching** | None (real-time DB queries) | Redis cache for availability queries with short TTL. Cache invalidation on booking/cancellation. |
| **Operating Hours** | Not enforced | Add dealership operating hours table; reject bookings outside hours. |
| **Smart Assignment** | First-available bay/technician | Least-utilized technician, workload balancing algorithms. |
| **Multi-Dealership** | Supported in schema | Add dealership-scoped authentication and authorization. |
| **Slot Granularity** | Fixed 30 minutes | Configurable per dealership or service type. |

---

## 10. Key Assumptions

1. Slot granularity is fixed at **30 minutes**. Service durations not divisible by 30 are rounded up.
2. A technician belongs to **one dealership** only.
3. **Any technician can use any bay** within their dealership — no bay-to-technician assignment.
4. **Operating hours are not enforced** in this version (availability scans 08:00–17:00 as a default).
5. The user **explicitly selects** which bay and technician to book (enabling direct concurrency testing).
6. The booking flow requires **all required skills** on the technician. Partial matches are rejected.
7. `CANCELLED` appointments **free their slots** — slot rows are deleted on cancellation.

---

## 11. GenAI Usage in the Design Phase

### Tool Used

**Claude Code** (Anthropic Claude Opus 4.6) — an agentic AI coding assistant operating in the terminal.

### How GenAI Assisted the Design

1. **Implementation Guide Creation:** Before writing any code, I authored a detailed `Implementation-Guide.md` specification covering architecture decisions, data model, concurrency strategy, API contracts, and project structure. This served as the authoritative prompt for Claude Code, ensuring the AI had full context of the design intent.

2. **Architecture Validation:** I used Claude to stress-test the concurrency design by discussing alternatives (distributed locks, optimistic locking) and documenting why the slot-chunking + PK constraint approach was chosen for this use case.

3. **Schema Design:** The database schema — particularly the slot tables with composite primary keys — was designed collaboratively. I specified the constraint requirements; Claude translated them into precise SQL DDL.

4. **API Contract Design:** I outlined the required endpoints and response shapes; Claude formalized them with proper HTTP status codes and error response structures.

### Verification Process

Every design decision was validated against the core requirement: **two concurrent booking requests for the same bay + time window must not both succeed**. The slot-chunking mechanism was traced through multiple scenarios (overlapping times, same bay/different tech, same tech/different bay) to verify correctness before implementation began.
