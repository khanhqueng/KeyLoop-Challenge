# Keyloop Technical Assessment — Scenario A: Unified Service Scheduler
## Implementation Guide for Claude Code

---

## 1. Project Overview

Build a **modular monolith** Spring Boot backend that solves the automotive dealership
appointment scheduling problem. The core challenge is preventing double-booking of
service bays and technicians under concurrent requests.

---

## 2. Architecture Decision: Modular Monolith

A modular monolith is chosen over microservices because:

- The booking transaction MUST atomically write to `appointments`, `bay_slots`, and
  `technician_slots` tables. Splitting these into separate services would require
  distributed transactions (Saga pattern) — unnecessary complexity.
- All domains are tightly coupled through the booking workflow.
- Modules have clear internal boundaries and can be extracted to microservices later
  if needed.

### Module Boundaries

```
modules/
  booking/      ← Core domain. Orchestrates the full booking workflow.
  scheduling/   ← Availability checking. Slot calculation logic.
  dealership/   ← Manages bays, technicians, skills.
  customer/     ← Manages customers and vehicles.
shared/         ← DB config, exceptions, base entities.
```

Modules communicate through Spring service interfaces only.
No module directly accesses another module's repository.

---

## 3. Tech Stack

| Layer | Technology | Justification |
|---|---|---|
| Language | Java 17 | LTS, modern features (records, sealed classes) |
| Framework | Spring Boot 3.x | Industry standard, excellent ecosystem |
| ORM | Spring Data JPA + Hibernate | Clean entity mapping, repository pattern |
| Database | MySQL 8.0 (InnoDB engine ONLY) | InnoDB required for transactions + foreign keys |
| DB Migration | Flyway | Version-controlled schema, production-grade |
| Cache | Redis 7 (Spring Data Redis) | Slot availability caching |
| API Docs | Springdoc OpenAPI (Swagger UI) | Auto-generated, evaluator-friendly |
| Testing | JUnit 5 + Mockito + Testcontainers | Real DB tests, no mocking the constraint logic |
| Build | Maven | Standard, well-supported |
| Container | Docker + Docker Compose | Single command startup |

---

## 4. Data Model

### 4.1 Core Entities

```sql
-- V1__create_schema.sql (Flyway migration)

CREATE TABLE customers (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(255) NOT NULL,
    email       VARCHAR(255) NOT NULL,
    phone       VARCHAR(50),
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE vehicles (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    vin         VARCHAR(17) NOT NULL UNIQUE,
    make        VARCHAR(100) NOT NULL,
    model       VARCHAR(100) NOT NULL,
    year        INT NOT NULL,
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_vehicle_customer FOREIGN KEY (customer_id) REFERENCES customers(id)
);

CREATE TABLE dealerships (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(255) NOT NULL,
    address     TEXT,
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE skills (
    id      BIGINT AUTO_INCREMENT PRIMARY KEY,
    name    VARCHAR(255) NOT NULL UNIQUE   -- e.g. "EV Certified", "Transmission"
);

CREATE TABLE service_types (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    name                VARCHAR(255) NOT NULL,
    duration_minutes    INT NOT NULL        -- drives slot calculation, must be multiple of 30
);

CREATE TABLE service_type_skills (
    service_type_id BIGINT NOT NULL,
    skill_id        BIGINT NOT NULL,
    PRIMARY KEY (service_type_id, skill_id),
    FOREIGN KEY (service_type_id) REFERENCES service_types(id),
    FOREIGN KEY (skill_id) REFERENCES skills(id)
);

CREATE TABLE service_bays (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    dealership_id   BIGINT NOT NULL,
    name            VARCHAR(100) NOT NULL,  -- e.g. "Bay 1", "Bay 2"
    FOREIGN KEY (dealership_id) REFERENCES dealerships(id)
);

CREATE TABLE technicians (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    dealership_id   BIGINT NOT NULL,        -- technician belongs to one dealership
    name            VARCHAR(255) NOT NULL,
    FOREIGN KEY (dealership_id) REFERENCES dealerships(id)
);

CREATE TABLE technician_skills (
    technician_id   BIGINT NOT NULL,
    skill_id        BIGINT NOT NULL,
    PRIMARY KEY (technician_id, skill_id),
    FOREIGN KEY (technician_id) REFERENCES technicians(id),
    FOREIGN KEY (skill_id) REFERENCES skills(id)
);

CREATE TABLE appointments (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id     BIGINT NOT NULL,
    vehicle_id      BIGINT NOT NULL,
    dealership_id   BIGINT NOT NULL,
    service_type_id BIGINT NOT NULL,
    bay_id          BIGINT NOT NULL,
    technician_id   BIGINT NOT NULL,
    start_time      DATETIME NOT NULL,
    end_time        DATETIME NOT NULL,
    status          VARCHAR(50) NOT NULL DEFAULT 'CONFIRMED',  -- CONFIRMED, CANCELLED, COMPLETED
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (customer_id)     REFERENCES customers(id),
    FOREIGN KEY (vehicle_id)      REFERENCES vehicles(id),
    FOREIGN KEY (dealership_id)   REFERENCES dealerships(id),
    FOREIGN KEY (service_type_id) REFERENCES service_types(id),
    FOREIGN KEY (bay_id)          REFERENCES service_bays(id),
    FOREIGN KEY (technician_id)   REFERENCES technicians(id)
);
```

### 4.2 Slot Tables — The Concurrency Safety Layer

This is the core of double-booking prevention. Each appointment is chunked into
30-minute slots. The PRIMARY KEY acts as the unique constraint.

```sql
-- Prevents same bay being booked twice in any overlapping time
CREATE TABLE bay_slots (
    bay_id          BIGINT NOT NULL,
    slot_date       DATE NOT NULL,
    slot_time       TIME NOT NULL,          -- e.g. 14:00, 14:30, 15:00
    appointment_id  BIGINT NOT NULL,
    PRIMARY KEY (bay_id, slot_date, slot_time),   -- THE unique constraint
    FOREIGN KEY (bay_id)         REFERENCES service_bays(id),
    FOREIGN KEY (appointment_id) REFERENCES appointments(id)
);

-- Prevents same technician being assigned twice in any overlapping time
CREATE TABLE technician_slots (
    technician_id   BIGINT NOT NULL,
    slot_date       DATE NOT NULL,
    slot_time       TIME NOT NULL,
    appointment_id  BIGINT NOT NULL,
    PRIMARY KEY (technician_id, slot_date, slot_time),  -- THE unique constraint
    FOREIGN KEY (technician_id)  REFERENCES technicians(id),
    FOREIGN KEY (appointment_id) REFERENCES appointments(id)
);
```

**Why two tables?** Bay and technician are independent resources.
A bay can be free while the assigned technician is busy (double-booked human),
or a technician can be free while all bays are full. Both must be checked
and protected independently.

### 4.3 Seed Data (V2__seed_data.sql)

```sql
-- Skills
INSERT INTO skills (name) VALUES ('General Service'), ('EV Certified'), ('Transmission');

-- Service Types
INSERT INTO service_types (name, duration_minutes) VALUES
    ('Oil Change', 60),
    ('Full Service', 180),
    ('EV Battery Check', 90),
    ('Transmission Repair', 120);

-- service_type_skills
INSERT INTO service_type_skills VALUES (1, 1); -- Oil Change needs General Service
INSERT INTO service_type_skills VALUES (2, 1); -- Full Service needs General Service
INSERT INTO service_type_skills VALUES (3, 2); -- EV Battery needs EV Certified
INSERT INTO service_type_skills VALUES (4, 3); -- Transmission needs Transmission skill

-- Dealership
INSERT INTO dealerships (name, address) VALUES ('Keyloop Central', '123 Auto Street');

-- Service Bays
INSERT INTO service_bays (dealership_id, name) VALUES (1, 'Bay 1'), (1, 'Bay 2'), (1, 'Bay 3');

-- Technicians
INSERT INTO technicians (dealership_id, name) VALUES
    (1, 'Alice Smith'),
    (1, 'Bob Johnson'),
    (1, 'Carol White');

-- technician_skills
INSERT INTO technician_skills VALUES (1, 1), (1, 2); -- Alice: General + EV
INSERT INTO technician_skills VALUES (2, 1), (2, 3); -- Bob: General + Transmission
INSERT INTO technician_skills VALUES (3, 1);          -- Carol: General only

-- Customer + Vehicle
INSERT INTO customers (name, email, phone) VALUES ('John Doe', 'john@example.com', '555-0100');
INSERT INTO vehicles (customer_id, vin, make, model, year)
    VALUES (1, '1HGBH41JXMN109186', 'Honda', 'Civic', 2020);
```

---

## 5. Concurrency Strategy

### The Problem
Two concurrent booking requests for the same bay + time window must not both succeed.
Standard optimistic locking doesn't apply (we're inserting new records, not updating
existing ones). Repeatable Read isolation doesn't prevent phantom inserts.

### The Solution: Slot Chunking + Unique Constraint

**Step 1 — Chunk service duration into 30-min slots:**
```
Service: Oil Change (60 mins), 14:00 start
Slots generated: [14:00, 14:30]

Service: Full Service (180 mins), 14:00 start
Slots generated: [14:00, 14:30, 15:00, 15:30, 16:00, 16:30]
```

**Step 2 — INSERT all slot rows inside one transaction:**
```
If any slot already exists → PRIMARY KEY violation → entire transaction rolls back
Both bay_slots AND technician_slots must succeed or nothing commits
```

**Step 3 — Concurrent request behavior:**
```
Request A: bay=1, tech=3, 14:00-15:00
Request B: bay=1, tech=4, 14:30-15:30  (overlaps Request A on bay)

Both pass availability check simultaneously (race window)

Request A commits first:
  bay_slots: (1, 2025-01-15, 14:00) ✅
  bay_slots: (1, 2025-01-15, 14:30) ✅

Request B tries to insert:
  bay_slots: (1, 2025-01-15, 14:30) → PRIMARY KEY VIOLATION
  → Full transaction rollback
  → BookingConflictException thrown
  → HTTP 409 returned to client
```

**Why not distributed locks?**
Distributed locks (Redis Redlock) are valid but add infrastructure complexity,
TTL/crash edge cases, and deadlock risk when acquiring multiple locks.
The DB constraint approach pushes correctness to the data layer where it belongs
and cannot be bypassed by application bugs. Distributed locks can be added as an
additional guard in multi-region deployments — document this as a future enhancement.

---

## 6. Project Structure

```
src/
  main/
    java/com/keyloop/scheduler/
      modules/
        booking/
          controller/
            BookingController.java
          service/
            BookingService.java           ← orchestrates full workflow
          dto/
            BookingRequestDto.java
            BookingResponseDto.java
            AvailabilityRequestDto.java
            AvailabilityResponseDto.java

        scheduling/
          service/
            AvailabilityService.java      ← queries bay_slots + technician_slots
            SlotService.java              ← chunks duration into 30-min slots
          repository/
            BaySlotRepository.java
            TechnicianSlotRepository.java
          entity/
            BaySlot.java
            TechnicianSlot.java

        dealership/
          controller/
            DealershipController.java
            BayController.java
            TechnicianController.java
          service/
            DealershipService.java
            BayService.java
            TechnicianService.java
          repository/
            DealershipRepository.java
            ServiceBayRepository.java
            TechnicianRepository.java
            ServiceTypeRepository.java
          entity/
            Dealership.java
            ServiceBay.java
            Technician.java
            Skill.java
            ServiceType.java

        customer/
          controller/
            CustomerController.java
          service/
            CustomerService.java
            VehicleService.java
          repository/
            CustomerRepository.java
            VehicleRepository.java
          entity/
            Customer.java
            Vehicle.java

        appointment/
          repository/
            AppointmentRepository.java
          entity/
            Appointment.java

      shared/
        entity/
          BaseEntity.java               ← createdAt, updatedAt
        exception/
          GlobalExceptionHandler.java   ← @RestControllerAdvice
          BookingConflictException.java ← maps to HTTP 409
          ResourceNotFoundException.java ← maps to HTTP 404
          ErrorResponse.java
        config/
          RedisConfig.java
          SwaggerConfig.java

    resources/
      db/migration/
        V1__create_schema.sql
        V2__seed_data.sql
      application.yml
      application-test.yml

  test/
    java/com/keyloop/scheduler/
      unit/
        scheduling/
          SlotServiceTest.java          ← test slot chunking logic
          AvailabilityServiceTest.java  ← test availability queries
        booking/
          BookingServiceTest.java       ← test orchestration logic
      integration/
        BookingIntegrationTest.java     ← Testcontainers, real DB
        ConcurrentBookingTest.java      ← proves constraint works under concurrency

docker-compose.yml
pom.xml
README.md
```

---

## 7. API Contract

### Base URL: `/api/v1`

---

#### POST `/appointments` — Book an appointment

**Request:**
```json
{
  "customerId": 1,
  "vehicleId": 1,
  "dealershipId": 1,
  "serviceTypeId": 1,
  "desiredStartTime": "2025-06-15T14:00:00"
}
```

**Response 201:**
```json
{
  "appointmentId": 42,
  "customerId": 1,
  "vehicleId": 1,
  "dealershipId": 1,
  "serviceTypeId": 1,
  "bayId": 2,
  "technicianId": 3,
  "startTime": "2025-06-15T14:00:00",
  "endTime": "2025-06-15T15:00:00",
  "status": "CONFIRMED"
}
```

**Response 409 (double-booking race condition):**
```json
{
  "error": "BOOKING_CONFLICT",
  "message": "The selected time slot is no longer available. Please try another time."
}
```

**Response 422 (no availability):**
```json
{
  "error": "NO_AVAILABILITY",
  "message": "No available bay and qualified technician found for the requested time."
}
```

---

#### GET `/appointments/availability` — Check available slots

**Request params:** `dealershipId`, `serviceTypeId`, `date`

**Response 200:**
```json
{
  "availableSlots": [
    {
      "startTime": "2025-06-15T09:00:00",
      "endTime": "2025-06-15T10:00:00",
      "availableBays": [1, 2],
      "availableTechnicians": [1, 3]
    },
    {
      "startTime": "2025-06-15T11:00:00",
      "endTime": "2025-06-15T12:00:00",
      "availableBays": [1],
      "availableTechnicians": [1]
    }
  ]
}
```

---

#### GET `/appointments/{id}` — Get appointment details
#### DELETE `/appointments/{id}` — Cancel appointment (sets status=CANCELLED, deletes slots)

---

#### Supporting CRUD endpoints (for seed/setup):
```
GET/POST   /customers
GET        /customers/{id}
GET/POST   /customers/{id}/vehicles

GET/POST   /dealerships
GET        /dealerships/{id}/bays
GET        /dealerships/{id}/technicians

GET        /service-types
```

---

## 8. Core Service Logic

### 8.1 SlotService — chunk time into slots

```java
@Service
public class SlotService {

    private static final int SLOT_MINUTES = 30;

    /**
     * Generates all 30-minute slot times for a given start time and duration.
     * Example: start=14:00, duration=90min → [14:00, 14:30, 15:00]
     */
    public List<LocalTime> generateSlots(LocalTime startTime, int durationMinutes) {
        if (durationMinutes % SLOT_MINUTES != 0) {
            // Round up to nearest 30 mins
            durationMinutes = (int) Math.ceil((double) durationMinutes / SLOT_MINUTES) * SLOT_MINUTES;
        }
        List<LocalTime> slots = new ArrayList<>();
        LocalTime current = startTime;
        int slotsNeeded = durationMinutes / SLOT_MINUTES;
        for (int i = 0; i < slotsNeeded; i++) {
            slots.add(current);
            current = current.plusMinutes(SLOT_MINUTES);
        }
        return slots;
    }
}
```

### 8.2 AvailabilityService — find free bays and technicians

```java
@Service
public class AvailabilityService {

    // Find bays with NO slot rows for ANY of the requested slots
    public List<ServiceBay> findAvailableBays(Long dealershipId, LocalDate date, List<LocalTime> slots) {
        // Query: bays at dealership WHERE bay_id NOT IN (
        //   SELECT bay_id FROM bay_slots
        //   WHERE slot_date = date AND slot_time IN (slots)
        // )
    }

    // Find technicians who:
    // 1. Have ALL required skills for the service type
    // 2. Have NO slot rows for ANY of the requested slots
    public List<Technician> findQualifiedAvailableTechnicians(
            Long dealershipId, Long serviceTypeId, LocalDate date, List<LocalTime> slots) {
        // Step 1: find technicians with all required skills
        // Step 2: filter by availability in technician_slots
    }
}
```

### 8.3 BookingService — the full workflow

```java
@Service
public class BookingService {

    @Transactional  // CRITICAL: entire method is one atomic transaction
    public BookingResponseDto book(BookingRequestDto request) {

        // 1. Load and validate entities
        Customer customer = customerRepository.findById(request.customerId())
            .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        Vehicle vehicle = vehicleRepository.findById(request.vehicleId())
            .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found"));
        ServiceType serviceType = serviceTypeRepository.findById(request.serviceTypeId())
            .orElseThrow(() -> new ResourceNotFoundException("ServiceType not found"));

        // 2. Calculate time window
        LocalDateTime startTime = request.desiredStartTime();
        LocalDateTime endTime = startTime.plusMinutes(serviceType.getDurationMinutes());
        LocalDate date = startTime.toLocalDate();
        List<LocalTime> slots = slotService.generateSlots(startTime.toLocalTime(),
                                                          serviceType.getDurationMinutes());

        // 3. Find available resources (pre-check, best effort)
        List<ServiceBay> availableBays = availabilityService.findAvailableBays(
                request.dealershipId(), date, slots);
        List<Technician> qualifiedTechnicians = availabilityService
                .findQualifiedAvailableTechnicians(request.dealershipId(),
                                                   request.serviceTypeId(), date, slots);

        if (availableBays.isEmpty() || qualifiedTechnicians.isEmpty()) {
            throw new NoAvailabilityException("No available bay and qualified technician found.");
        }

        // 4. Pick first available (simple strategy; can be enhanced)
        ServiceBay bay = availableBays.get(0);
        Technician technician = qualifiedTechnicians.get(0);

        // 5. Create appointment record
        Appointment appointment = new Appointment();
        appointment.setCustomer(customer);
        appointment.setVehicle(vehicle);
        appointment.setDealership(dealershipRepository.getReferenceById(request.dealershipId()));
        appointment.setServiceType(serviceType);
        appointment.setBay(bay);
        appointment.setTechnician(technician);
        appointment.setStartTime(startTime);
        appointment.setEndTime(endTime);
        appointment.setStatus("CONFIRMED");
        appointment = appointmentRepository.save(appointment);

        // 6. Insert slot rows — THIS is where the unique constraint fires
        // If another request snuck in between step 3 and here, one of these
        // INSERTs will throw a DataIntegrityViolationException
        try {
            baySlotRepository.saveAll(
                slots.stream()
                     .map(slot -> new BaySlot(bay.getId(), date, slot, appointment.getId()))
                     .toList()
            );
            technicianSlotRepository.saveAll(
                slots.stream()
                     .map(slot -> new TechnicianSlot(technician.getId(), date, slot, appointment.getId()))
                     .toList()
            );
        } catch (DataIntegrityViolationException e) {
            // Unique constraint fired — another request won the race
            // @Transactional will rollback everything including the appointment INSERT
            throw new BookingConflictException("The selected time slot is no longer available.");
        }

        return BookingResponseDto.from(appointment);
    }
}
```

---

## 9. Exception Handling

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BookingConflictException.class)
    public ResponseEntity<ErrorResponse> handleConflict(BookingConflictException ex) {
        return ResponseEntity.status(409)
            .body(new ErrorResponse("BOOKING_CONFLICT", ex.getMessage()));
    }

    @ExceptionHandler(NoAvailabilityException.class)
    public ResponseEntity<ErrorResponse> handleNoAvailability(NoAvailabilityException ex) {
        return ResponseEntity.status(422)
            .body(new ErrorResponse("NO_AVAILABILITY", ex.getMessage()));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(404)
            .body(new ErrorResponse("NOT_FOUND", ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        return ResponseEntity.status(400)
            .body(new ErrorResponse("VALIDATION_ERROR", ex.getMessage()));
    }
}
```

---

## 10. application.yml

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/scheduler?useSSL=false&allowPublicKeyRetrieval=true
    username: root
    password: secret
    driver-class-name: com.mysql.cj.jdbc.Driver
    hikari:
      maximum-pool-size: 10
      connection-timeout: 30000

  jpa:
    hibernate:
      ddl-auto: validate          # Flyway manages schema, Hibernate only validates
    show-sql: false
    properties:
      hibernate:
        dialect: org.hibernate.dialect.MySQL8Dialect
        format_sql: true

  flyway:
    enabled: true
    locations: classpath:db/migration

  data:
    redis:
      host: localhost
      port: 6379
      timeout: 2000ms

springdoc:
  api-docs:
    path: /api-docs
  swagger-ui:
    path: /swagger-ui.html

logging:
  level:
    com.keyloop.scheduler: DEBUG
    org.springframework.transaction: DEBUG   # shows transaction boundaries
```

---

## 11. build.gradle

```groovy
plugins {
    id 'java'
    id 'org.springframework.boot' version '3.2.5'
    id 'io.spring.dependency-management' version '1.1.4'
}

group = 'com.keyloop'
version = '0.0.1-SNAPSHOT'

java {
    sourceCompatibility = JavaVersion.VERSION_17
}

configurations {
    compileOnly {
        extendsFrom annotationProcessor
    }
}

repositories {
    mavenCentral()
}

dependencies {
    // Spring Boot
    implementation 'org.springframework.boot:spring-boot-starter-web'
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    implementation 'org.springframework.boot:spring-boot-starter-data-redis'
    implementation 'org.springframework.boot:spring-boot-starter-validation'

    // MySQL
    runtimeOnly 'com.mysql:mysql-connector-j'

    // Flyway
    implementation 'org.flywaydb:flyway-mysql'

    // Lombok
    compileOnly 'org.projectlombok:lombok'
    annotationProcessor 'org.projectlombok:lombok'

    // OpenAPI / Swagger
    implementation 'org.springdoc:springdoc-openapi-starter-webmvc-ui:2.3.0'

    // Testing
    testImplementation 'org.springframework.boot:spring-boot-starter-test'
    testImplementation 'org.testcontainers:junit-jupiter'
    testImplementation 'org.testcontainers:mysql'
}

dependencyManagement {
    imports {
        mavenBom "org.testcontainers:testcontainers-bom:1.19.7"
    }
}

tasks.named('test') {
    useJUnitPlatform()
}
```

---

## 12. Docker Compose

```yaml
# docker-compose.demo.yml
services:
  mysql:
    image: mysql:8.0
    environment:
      MYSQL_DATABASE: scheduler
      MYSQL_ROOT_PASSWORD: secret
    ports:
      - "3306:3306"
    volumes:
      - mysql_data:/var/lib/mysql
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost"]
      interval: 10s
      timeout: 5s
      retries: 5

  redis:
    image: redis:7-alpine
    ports:
      - "6379:6379"

  app:
    build: .
    depends_on:
      mysql:
        condition: service_healthy
      redis:
        condition: service_started
    ports:
      - "8080:8080"
    environment:
      SPRING_DATASOURCE_URL: jdbc:mysql://mysql:3306/scheduler?useSSL=false&allowPublicKeyRetrieval=true
      SPRING_DATASOURCE_USERNAME: root
      SPRING_DATASOURCE_PASSWORD: secret
      SPRING_DATA_REDIS_HOST: redis

volumes:
  mysql_data:
```

---

## 13. Tests to Implement

### Unit Tests

**SlotServiceTest.java**
```
- generateSlots(14:00, 60) → [14:00, 14:30]
- generateSlots(14:00, 90) → [14:00, 14:30, 15:00]  (rounds up 90 min to 3 slots)
- generateSlots(14:00, 30) → [14:00]
- generateSlots(09:00, 180) → [09:00, 09:30, 10:00, 10:30, 11:00, 11:30]
```

**AvailabilityServiceTest.java**
```
- Returns bay when no slots occupied
- Excludes bay when any slot is occupied
- Returns technician when qualified and free
- Excludes technician when not qualified (missing skill)
- Excludes technician when qualified but slot occupied
```

**BookingServiceTest.java**
```
- Throws NoAvailabilityException when no bays available
- Throws NoAvailabilityException when no qualified technicians
- Returns BookingResponseDto on success
- Throws BookingConflictException on DataIntegrityViolationException
```

### Integration Tests (Testcontainers)

**BookingIntegrationTest.java**
```
- Full booking flow: POST /appointments → 201 with confirmed record
- Second booking for same slot → 409 conflict
- Booking after cancellation → 201 succeeds (slots freed)
- Booking with non-existent customer → 404
- Booking with no availability → 422
```

**ConcurrentBookingTest.java** ← Most important test
```java
@Test
void concurrentBookings_onlyOneSucceeds() throws InterruptedException {
    int threadCount = 10;
    CountDownLatch latch = new CountDownLatch(1);
    ExecutorService executor = Executors.newFixedThreadPool(threadCount);
    AtomicInteger successCount = new AtomicInteger(0);
    AtomicInteger conflictCount = new AtomicInteger(0);

    for (int i = 0; i < threadCount; i++) {
        executor.submit(() -> {
            latch.await();
            // All 10 threads try to book the exact same slot simultaneously
            try {
                bookingService.book(sameSlotRequest());
                successCount.incrementAndGet();
            } catch (BookingConflictException e) {
                conflictCount.incrementAndGet();
            }
        });
    }

    latch.countDown(); // Release all threads at once
    executor.awaitTermination(10, TimeUnit.SECONDS);

    assertThat(successCount.get()).isEqualTo(1);      // exactly one wins
    assertThat(conflictCount.get()).isEqualTo(9);     // rest get 409
}
```

---

## 14. Key Assumptions (Document in README)

1. Slot granularity is fixed at **30 minutes**. Service durations not divisible by 30
   are rounded up to the nearest slot boundary.
2. A technician belongs to **one dealership** only. No floating technicians.
3. **Any technician can use any bay** — no bay-to-technician assignment.
4. Operating hours are **not enforced** in this version. A future enhancement would
   add dealership operating hours and reject bookings outside those hours.
5. The system assigns the **first available** bay and technician. A future enhancement
   could implement smarter assignment (e.g., least-utilized technician, nearest bay).
6. The booking flow requires **all required skills** to be present on the technician.
   Partial skill matches are rejected.
7. `CANCELLED` appointments **free their slots** — the slot rows are deleted on cancellation,
   making the time available for new bookings.

---

## 15. Implementation Order (Suggested)

Follow this order to have a runnable app as early as possible:

```
1. Project setup: Spring Boot init, pom.xml, Docker Compose
2. Flyway migrations: V1__create_schema.sql, V2__seed_data.sql
3. Entities: all JPA entity classes with relationships
4. Repositories: Spring Data JPA repositories for all entities
5. SlotService: slot chunking logic + unit tests
6. AvailabilityService: bay and technician availability queries + unit tests
7. BookingService: full booking workflow + unit tests
8. BookingController: POST /appointments endpoint
9. GlobalExceptionHandler: all exception mappings
10. AvailabilityController: GET /appointments/availability
11. Supporting CRUD controllers: customers, dealerships, bays, technicians
12. Integration tests: BookingIntegrationTest + ConcurrentBookingTest
13. Swagger config: verify UI at /swagger-ui.html
14. README: build/run/test instructions + AI Collaboration Narrative
```

---

## 16. README Structure (Required by Assessment)

```markdown
# Keyloop Service Scheduler

## Quick Start
docker compose up --build
# App: http://localhost:8080
# Swagger: http://localhost:8080/swagger-ui.html

## Build & Run
./gradlew bootJar
java -jar build/libs/scheduler-0.0.1-SNAPSHOT.jar

## Run Tests
./gradlew test

## API Examples
[curl examples for each endpoint]

## AI Collaboration Narrative
[Describe how you used Claude: design decisions, prompting strategy,
what you validated, what you changed, how you ensured quality]
```

---

*This guide should be treated as the authoritative spec for implementation.
Where any detail is ambiguous, apply the most conservative/safe interpretation
and document the assumption made.*