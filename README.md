# Keyloop Service Scheduler

Appointment scheduling system for automotive dealerships with double-booking prevention.

**Scenario A: The Unified Service Scheduler**

---

## Quick Start

> **Prerequisites:** Docker installed and running. That's it.

```bash
./run-demo.sh
```

| | URL |
|---|---|
| App | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |

```bash
# Stop
docker compose -f docker-compose.demo.yml down

# Stop and reset data
docker compose -f docker-compose.demo.yml down -v
```

---

## How to Test Double-Booking Prevention

This is the core feature. To see it in action:

1. Open http://localhost:8080 in **two browser tabs**
2. In both tabs: select customer, vehicle, dealership, service type, and a date
3. Click **Check Availability** in both tabs
4. In both tabs: select the **same time slot**, **same bay**, **same technician**
5. Click **Book** in both tabs quickly

One will succeed (201). The other will fail with a **409 Conflict** — the database prevented the double-booking.

---

## Pre-Loaded Demo Data

| | |
|---|---|
| **Dealership** | Keyloop Central (3 bays) |
| **Technicians** | Alice (General + EV), Bob (General + Transmission), Carol (General) |
| **Services** | Oil Change (60 min), Full Service (180 min), EV Battery Check (90 min), Transmission Repair (120 min) |
| **Customer** | John Doe with a 2020 Honda Civic |

---

## API Endpoints

Base: `/api/v1`

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/appointments` | Book appointment → 201 / 409 / 422 |
| `GET` | `/appointments/{id}` | Get appointment |
| `DELETE` | `/appointments/{id}` | Cancel appointment (frees slots) |
| `GET` | `/appointments/availability` | Check available slots |
| `GET/POST` | `/customers` | List / create customers |
| `GET/POST` | `/customers/{id}/vehicles` | List / add vehicles |
| `GET` | `/dealerships` | List dealerships |
| `GET` | `/dealerships/{id}/bays` | List bays |
| `GET` | `/dealerships/{id}/technicians` | List technicians |
| `GET` | `/service-types` | List service types |

### curl Examples

```bash
# Check availability
curl "http://localhost:8080/api/v1/appointments/availability?dealershipId=1&serviceTypeId=1&date=2025-06-15"

# Book an appointment
curl -X POST http://localhost:8080/api/v1/appointments \
  -H "Content-Type: application/json" \
  -d '{"customerId":1,"vehicleId":1,"dealershipId":1,"serviceTypeId":1,"bayId":1,"technicianId":1,"desiredStartTime":"2025-06-15T14:00:00"}'

# Try to double-book same bay → 409 Conflict
curl -X POST http://localhost:8080/api/v1/appointments \
  -H "Content-Type: application/json" \
  -d '{"customerId":1,"vehicleId":1,"dealershipId":1,"serviceTypeId":1,"bayId":1,"technicianId":3,"desiredStartTime":"2025-06-15T14:30:00"}'

# Cancel
curl -X DELETE http://localhost:8080/api/v1/appointments/1
```

---

## Run Tests

```bash
# Unit tests (no Docker needed)
./gradlew test --tests "com.keyloop.scheduler.unit.*"

# Integration tests (needs Docker for Testcontainers)
./gradlew test --tests "com.keyloop.scheduler.integration.*"
```

| Test | What It Proves |
|---|---|
| `SlotServiceTest` | Slot chunking works for 30/60/90/180 min durations |
| `AvailabilityServiceTest` | Bay/technician availability filtering is correct |
| `BookingServiceTest` | Booking succeeds, PK violation → 409, invalid entities → 404 |
| `BookingIntegrationTest` | Full HTTP lifecycle: book → conflict → cancel → rebook |
| `ConcurrentBookingTest` | 10 simultaneous threads, same bay+tech+time → exactly 1 wins |

---

## Build from Source (Optional)

```bash
# Prerequisites: Java 17+, Docker

# Option 1: Full Docker stack
docker compose up --build

# Option 2: Local development
docker compose up mysql redis -d
./gradlew bootRun
```

---

## Architecture

Modular monolith — single Spring Boot app with clear module boundaries.

```
modules/
  booking/      ← Orchestrates booking workflow, exposes REST API
  scheduling/   ← Slot chunking (30-min), availability queries
  dealership/   ← Bays, technicians, skills, service types
  customer/     ← Customers and vehicles
  appointment/  ← Appointment entity
shared/         ← Exception handling, Swagger config
```

### How Double-Booking Prevention Works

1. Service duration chunked into 30-min slot rows
2. `bay_slots` PK = `(bay_id, slot_date, slot_time)` — duplicate INSERT is physically impossible
3. `technician_slots` PK = `(technician_id, slot_date, slot_time)` — same for technicians
4. All inserts in one `@Transactional` — PK violation → full rollback → HTTP 409

**Key detail:** JPA entities implement `Persistable.isNew() = true` to force INSERT (not merge/UPDATE), ensuring the database constraint actually fires.

### Tech Stack

Java 17 · Spring Boot 3.4 · Spring Data JPA · MySQL 8.0 (InnoDB) · Flyway · Springdoc OpenAPI · Docker · JUnit 5 + Testcontainers

---

## AI Collaboration Narrative

### Strategy

I used **Claude Code (Claude Opus 4.6)** as my AI collaborator. My role: **architect and verifier**. The AI's role: **implementation accelerator**.

### Phase 1 — Design First

Before writing code, I created a detailed `Implementation-Guide.md` — a 16-section spec covering architecture, data model, concurrency strategy, API contracts, and project structure. This gave the AI full context to generate a coherent codebase in one pass, rather than assembling disconnected snippets.

### Phase 2 — Phased Implementation

The AI implemented in order: build config → entities → repositories → services → controllers → tests → frontend. After each phase I verified compilation and ran tests before proceeding.

### Phase 3 — Bug Discovery

The most critical moment: after the AI generated the slot entities with `@IdClass`, I manually tested booking the same bay + time twice. It **succeeded silently** — the second booking overwrote the first.

**Root cause:** JPA's `save()` calls `merge()` when IDs are populated. With composite PKs, IDs are always set, so Hibernate does SELECT → UPDATE instead of INSERT. No constraint violation fires.

**Fix:** Implemented `Persistable<>` with `isNew() = true` on both slot entities, forcing INSERT. I identified the symptom; the AI diagnosed the root cause and proposed the fix.

This demonstrates why human verification is essential — the AI produced correct-looking code that silently violated the core business requirement.

### Phase 4 — Refinement

- Changed from auto-assignment to **user-selected bay/technician** for direct concurrency testing
- Added resource names to availability response for meaningful UI display
- Containerized and published to Docker Hub for one-command demo

### Key Takeaway

AI excels at structure and boilerplate. It struggles with subtle framework behaviors (JPA merge vs persist). The combination of specification-driven prompting + manual testing + AI-assisted debugging was highly effective.
