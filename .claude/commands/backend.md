# Backend Skill — Keyloop Scheduler

## Architecture Rules
- Modular monolith: modules communicate through Spring service interfaces only
- No module directly accesses another module's repository
- Base package: `com.keyloop.scheduler`
- Module structure: `controller/ → service/ → repository/ → entity/`

## Adding a New Entity
1. Create entity class in the correct module's `entity/` package
2. Use `@Entity`, `@Table`, `@Getter`, `@Setter`, `@NoArgsConstructor` (Lombok)
3. Use `@JsonIgnore` on lazy `@ManyToOne` relationships to prevent serialization issues
4. Add Flyway migration in `src/main/resources/db/migration/` (increment version: V3__, V4__, etc.)
5. Create Spring Data JPA repository interface extending `JpaRepository<Entity, Long>`
6. Never use `ddl-auto: update` — Flyway manages all schema changes

## Adding a New Endpoint
1. Create/update controller in the module's `controller/` package
2. Use `@RestController`, `@RequestMapping("/api/v1/...")`
3. Inject service (not repository) via `@RequiredArgsConstructor`
4. Return `ResponseEntity<>` with appropriate status codes
5. Use `@Valid @RequestBody` for POST/PUT with validation
6. Add `@Transactional` on service methods, `readOnly = true` for queries

## Adding a New Service
1. Create in the module's `service/` package
2. `@Service` + `@RequiredArgsConstructor`
3. Inject repositories from the SAME module only
4. For cross-module data: inject the other module's service, never its repository

## Slot/Booking Changes
- CRITICAL: `BaySlot` and `TechnicianSlot` must keep `Persistable<>.isNew() = true`
- Slot granularity is 30 minutes — changing this affects `SlotService` + all slot table PKs
- Booking flow: validate entities → calculate slots → save appointment → insert slot rows → catch PK violation
- The `@Transactional` on `BookingService.book()` is what makes the rollback work

## Exception Handling
- `ResourceNotFoundException` → 404
- `NoAvailabilityException` → 422
- `BookingConflictException` → 409 (triggered by `DataIntegrityViolationException`)
- All handled in `GlobalExceptionHandler` — add new exception types there

## Testing Patterns
- Unit tests: `@ExtendWith(MockitoExtension.class)`, `@Mock` dependencies, `@InjectMocks` service
- Integration tests: `@SpringBootTest` + `@Testcontainers` + `MySQLContainer`
- Exclude Redis in integration tests via `SPRING_AUTOCONFIGURE_EXCLUDE`
- Concurrency tests: `CountDownLatch` + `ExecutorService` to release threads simultaneously

## Database
- MySQL 8.0, InnoDB only (needed for transactions + FK)
- Flyway migrations: `V{n}__description.sql` in `src/main/resources/db/migration/`
- Connection: `jdbc:mysql://localhost:3306/scheduler`, user=root, password=secret
- HikariCP pool: max 10 connections

## Dependencies (build.gradle)
- Spring Boot 3.4.5 + dependency-management 1.1.7
- `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`
- `mysql-connector-j` (runtime), `flyway-mysql`, `lombok`, `springdoc-openapi-starter-webmvc-ui`
- Test: `spring-boot-starter-test`, `testcontainers:junit-jupiter`, `testcontainers:mysql`