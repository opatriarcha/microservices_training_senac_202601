# Spring Cloud Microservices — Educational Project

A hands-on Spring Cloud project demonstrating the most important microservices patterns.
Each concept is isolated so it can be studied, run, and tested independently.

---

## Architecture Overview

```
                        ┌─────────────────────┐
                        │     API Gateway      │
                        │       :8080          │
                        │  (Spring Gateway)    │
                        └──────────┬──────────┘
                                   │
              lb://student-service │ lb://course-service
                     ┌─────────────┴─────────────┐
                     │                           │
          ┌──────────▼──────────┐   ┌────────────▼────────────┐
          │   student-service   │   │     course-service       │
          │       :8081         │◄──│         :8082            │
          │   JPA / H2 CRUD     │   │  CQRS · Saga · CB        │
          └─────────────────────┘   │  Retry · OpenFeign       │
                                    └─────────────────────────┘
                    ▲                            ▲
                    │      All services          │
                    └──────────┬─────────────────┘
                               │
               ┌───────────────┴──────────────┐
               │                              │
    ┌──────────▼──────────┐       ┌───────────▼──────────┐
    │   Config Server      │       │    Eureka Server      │
    │      :8888           │       │       :8761           │
    │ reads config-repo/   │       │  Service Registry     │
    └─────────────────────┘       └──────────────────────┘
```

---

## Spring Cloud Patterns Demonstrated

| Pattern | Where | Description |
|---------|-------|-------------|
| **Config Server** | `config-server` | All services pull YAML config from a local git repo at startup |
| **Service Discovery** | `eureka-server` | Every service registers; Gateway routes using `lb://` URIs |
| **API Gateway** | `api-gateway` | Single entry point — routes `/api/students/**` and `/api/courses/**` |
| **Client-side Load Balancer** | `api-gateway` | `lb://` prefix lets Spring Cloud pick a healthy instance from Eureka |
| **OpenFeign** | `course-service` | Declarative HTTP client calling `student-service` by name |
| **Circuit Breaker** | `course-service` | Resilience4j `@CircuitBreaker` on `StudentVerificationService` |
| **Retry** | `course-service` | Resilience4j `@Retry` on `CourseService.getCourseWithStudent` |
| **CQRS** | `course-service` | Separate command/query handlers and controllers |
| **Saga (Choreography)** | `course-service` | Enrollment saga with domain events and compensating transaction |

---

## Pattern Deep-Dives

### Config Server
`config-server` reads YAML files from `config-repo/` (a local git repo).  
Every other service uses `spring.config.import: optional:configserver:${CONFIG_SERVER_URL:...}`.

```
config-repo/
├── application.yml          ← shared by all services
├── student-service.yml      ← overrides for student-service
└── course-service.yml       ← overrides for course-service
```

### Eureka — Service Discovery
`eureka-server` acts as service registry. Self-preservation mode is disabled
(`enable-self-preservation: false`) to prevent the EMERGENCY banner in dev.
Clients heartbeat every 5 s and are evicted after 10 s of silence.

### API Gateway + Load Balancer
Routes defined in `api-gateway/application.yml`:
```yaml
routes:
  - id: student-service
    uri: lb://student-service   # lb:// = client-side load balancing via Eureka
    predicates:
      - Path=/api/students/**
    filters:
      - StripPrefix=1           # removes /api prefix before forwarding
```

### OpenFeign
`StudentClient` in `course-service` calls `student-service` by its Eureka name:
```java
@FeignClient(name = "student-service", fallback = StudentClientFallback.class)
public interface StudentClient {
    @GetMapping("/students/{id}")
    StudentDTO getStudent(@PathVariable Long id);
}
```

### Circuit Breaker
`StudentVerificationService` uses `@CircuitBreaker` to protect the enrollment saga:
```java
@CircuitBreaker(name = "studentVerification", fallbackMethod = "fallback")
public boolean verify(Long studentId) { ... }

public boolean fallback(Long studentId, Exception ex) { return false; }
```
Config (`application.yml`):
```yaml
resilience4j.circuitbreaker.instances.studentVerification:
  slidingWindowSize: 5
  failureRateThreshold: 60
  waitDurationInOpenState: 10s
```
> **Why a separate bean?** Spring AOP cannot intercept `this.method()` calls within the
> same bean. `StudentVerificationService` is extracted so the CB proxy is always active.

### Retry
`CourseService.getCourseWithStudent` retries up to 3 times on transient failures:
```java
@Retry(name = "studentService", fallbackMethod = "getCourseWithStudentFallback")
public Optional<CourseWithStudentDTO> getCourseWithStudent(Long courseId) { ... }
```
The fallback returns the course with a placeholder student (`name = "Unavailable"`).

### CQRS — Command Query Responsibility Segregation
State changes flow through **command handlers**; reads go through **query handlers**.

```
POST/PUT/DELETE /courses/commands/**  →  CourseCommandHandler  →  writes
GET             /courses/queries/**   →  CourseQueryHandler    →  reads (@Transactional readOnly)
```

Key classes:
| Class | Responsibility |
|-------|---------------|
| `CreateCourseCommand` / `UpdateCourseCommand` / `DeleteCourseCommand` | Immutable write intents (records) |
| `CourseCommandHandler` | Validates and persists commands |
| `GetAllCoursesQuery` / `GetCourseByIdQuery` | Immutable read intents (records) |
| `CourseQueryHandler` | Reads with `@Transactional(readOnly = true)` |

### Saga (Choreography)
Enrolling a student in a course is a multi-step distributed transaction:

```
POST /enrollments
        │
        ▼
[Step 1] Save Enrollment(PENDING) — publish EnrollmentCreatedEvent
        │
        ▼
[Step 2] StudentVerificationService.verify() — @CircuitBreaker
        │
   ┌────┴─────┐
   │ success  │ failure (fallback)
   ▼          ▼
COMPLETED  COMPENSATED
   │          │
   ▼          ▼
EnrollmentCompletedEvent   EnrollmentCompensatedEvent
```

In production these events would go to a message broker (Kafka / RabbitMQ)
so other services can react. Here `ApplicationEventPublisher` is used to
keep the project self-contained.

---

## Running the Project

### Option 1 — Script (builds + starts all services)
```bash
./start-all.sh    # builds all JARs, starts in dependency order with health checks
./stop-all.sh     # gracefully stops all
```

### Option 2 — Docker Compose
```bash
docker compose up --build    # builds images and starts the full stack
docker compose down          # stop and remove containers
docker compose logs -f       # follow all logs
```

### Option 3 — Manual (each service in its own terminal)
Start in this order — each service depends on the previous:

```bash
# 1. Config Server (all others read config from here)
cd config-server && mvn spring-boot:run

# 2. Eureka Server (all others register here)
cd eureka-server && mvn spring-boot:run

# 3. Student Service
cd student-service && mvn spring-boot:run

# 4. Course Service
cd course-service && mvn spring-boot:run

# 5. API Gateway (last — depends on all others being in Eureka)
cd api-gateway && mvn spring-boot:run
```

---

## Key URLs

| Service | URL |
|---------|-----|
| Eureka Dashboard | http://localhost:8761 |
| Config Server | http://localhost:8888 |
| API Gateway | http://localhost:8080 |
| Student Service (direct) | http://localhost:8081 |
| Course Service (direct) | http://localhost:8082 |
| H2 Console — Student | http://localhost:8081/h2-console |
| H2 Console — Course | http://localhost:8082/h2-console |

---

## API Reference

### Via API Gateway (recommended — uses load balancing)

#### Student Service
```
GET    /api/students           list all students
GET    /api/students/{id}      get student by id
POST   /api/students           create student
DELETE /api/students/{id}      delete student
```

#### Course Service — Standard
```
GET    /api/courses            list all courses
GET    /api/courses/{id}       get course by id
POST   /api/courses            create course
DELETE /api/courses/{id}       delete course
GET    /api/courses/{id}/student   cross-service: course + student info (Feign + Retry)
```

#### Course Service — CQRS Endpoints
```
POST   /api/courses/commands           create course (command side)
PUT    /api/courses/commands/{id}      update course (command side)
DELETE /api/courses/commands/{id}      delete course (command side)
GET    /api/courses/queries            list all courses (query side)
GET    /api/courses/queries/{id}       get course by id (query side)
```

#### Saga — Enrollment
```
POST   /api/enrollments        start enrollment saga
```

### Payloads and Response Shapes

#### Student
```jsonc
// POST /api/students — request
{ "name": "Alice", "email": "alice@example.com", "age": 22 }

// response (201 Created)
{ "id": 1, "name": "Alice", "email": "alice@example.com", "age": 22 }
```

#### Course (standard)
```jsonc
// POST /api/courses — request
// studentId is stored as a local FK (no DB join to student-service)
{ "title": "Spring Cloud", "description": "Microservices patterns", "studentId": 1 }

// response (201 Created)
{ "id": 1, "title": "Spring Cloud", "description": "Microservices patterns", "studentId": 1 }
```

#### Course (CQRS command side)
```jsonc
// POST /api/courses/commands — request (same shape as standard)
{ "title": "Spring Cloud", "description": "Microservices patterns", "studentId": 1 }

// PUT /api/courses/commands/{id} — request
{ "title": "Updated Title", "description": "Updated desc", "studentId": 2 }
```

#### Course with student (Feign cross-service call)
```jsonc
// GET /api/courses/{id}/student — response
// Returns the course + live student data fetched via Feign from student-service.
// If student-service is down, @Retry retries 3 times then returns the fallback below.
{
  "course": {
    "id": 1, "title": "Spring Cloud", "description": "Microservices patterns", "studentId": 1
  },
  "student": {
    "id": 1, "name": "Alice", "email": "alice@example.com", "age": 22
  }
}

// Fallback response (when student-service is unreachable after all retries)
{
  "course": { ... },
  "student": { "id": 1, "name": "Unavailable", "email": "N/A", "age": 0 }
}
```

#### Enrollment (Saga)
```jsonc
// POST /api/enrollments — request
{ "studentId": 1, "courseId": 1 }

// response (201 Created) — status reflects saga outcome
// Happy path: student-service responded OK
{ "id": 1, "studentId": 1, "courseId": 1, "status": "COMPLETED" }

// Compensated: student-service was unreachable (circuit breaker fallback)
{ "id": 1, "studentId": 1, "courseId": 1, "status": "COMPENSATED" }

// Error: course does not exist → 400 Bad Request
{ "error": "Course not found: 999" }
```

### Example Requests
```bash
# Create a student
curl -X POST http://localhost:8080/api/students \
  -H "Content-Type: application/json" \
  -d '{"name":"Alice","email":"alice@example.com","age":22}'

# Create a course (standard endpoint)
curl -X POST http://localhost:8080/api/courses \
  -H "Content-Type: application/json" \
  -d '{"title":"Spring Cloud","description":"Microservices patterns","studentId":1}'

# Create a course (CQRS command side)
curl -X POST http://localhost:8080/api/courses/commands \
  -H "Content-Type: application/json" \
  -d '{"title":"Spring Cloud","description":"Microservices patterns","studentId":1}'

# List all courses (CQRS query side)
curl http://localhost:8080/api/courses/queries

# Get course with live student data (Feign + Retry + fallback)
curl http://localhost:8080/api/courses/1/student

# Enroll student in course (triggers saga → COMPLETED or COMPENSATED)
curl -X POST http://localhost:8080/api/enrollments \
  -H "Content-Type: application/json" \
  -d '{"studentId":1,"courseId":1}'
```

---

## Running Tests

```bash
# All tests from root (no services need to be running)
mvn test

# Single module
cd course-service && mvn test
cd student-service && mvn test
```

Tests are fully self-contained — Eureka and Config Server are disabled via
`@TestPropertySource(properties = {"eureka.client.enabled=false", ...})`.

### Test Coverage in `course-service` (44 tests)

| Test Class | Type | What it covers |
|-----------|------|----------------|
| `CourseCommandHandlerTest` | Unit | CQRS: create, update, delete commands; not-found errors |
| `CourseQueryHandlerTest` | Unit | CQRS: get-all, get-by-id; never calls write methods |
| `CourseServiceTest` | Unit | Basic CRUD via CourseService |
| `CourseServiceRetryTest` | Unit | Retry: first-attempt, retry-then-succeed, exhausted, metrics |
| `EnrollmentSagaTest` | Unit | Saga: completed, compensated, unknown-course, event publishing |
| `CqrsIntegrationTest` | Integration | Command and query controllers share the same data store |
| `CourseControllerIntegrationTest` | Integration | Standard CRUD REST endpoints |
| `CourseRetryIntegrationTest` | Integration | `@Retry` AOP active — verify invocation count and fallback |
| `EnrollmentSagaIntegrationTest` | Integration | Full saga: PENDING→COMPLETED, PENDING→COMPENSATED, 400 on bad course |
| `CircuitBreakerIntegrationTest` | Integration | CB starts CLOSED, opens after threshold, fallback on OPEN state |

---

## Project Structure

```
spring-cloud/
├── pom.xml                              ← Parent POM (Spring Boot 3.2.5, Cloud 2023.0.1)
├── config-repo/                         ← Local git repo read by Config Server
│   ├── application.yml                  ← Shared config (eureka heartbeat tuning, actuator)
│   ├── student-service.yml
│   └── course-service.yml
├── config-server/      :8888            ← @EnableConfigServer
├── eureka-server/      :8761            ← @EnableEurekaServer
├── api-gateway/        :8080            ← Spring Cloud Gateway + lb:// routing
├── student-service/    :8081            ← JPA CRUD, Eureka client, Config client
└── course-service/     :8082
    └── src/main/java/com/education/courseservice/
        ├── client/                      ← OpenFeign client + fallback
        ├── controller/                  ← REST controllers + GlobalExceptionHandler
        ├── cqrs/
        │   ├── command/                 ← Commands (records) + CourseCommandHandler
        │   └── query/                   ← Queries (records) + CourseQueryHandler
        ├── model/                       ← Course, Enrollment, EnrollmentStatus
        ├── repository/                  ← CourseRepository, EnrollmentRepository (JPA)
        ├── saga/
        │   ├── EnrollmentSaga.java      ← Orchestrates enrollment saga steps
        │   ├── StudentVerificationService.java  ← @CircuitBreaker (separate bean)
        │   ├── event/                   ← EnrollmentCreated/Completed/Compensated events
        │   └── listener/                ← EnrollmentEventListener
        └── service/                     ← CourseService (@Retry + CB fallback)
```

---

## Environment Variables

All services use sensible local defaults. Override for Docker or other environments:

| Variable | Default | Used by |
|----------|---------|---------|
| `CONFIG_SERVER_URL` | `http://localhost:8888` | student-service, course-service, api-gateway |
| `EUREKA_URL` | `http://localhost:8761/eureka/` | all services |
| `CONFIG_REPO_URI` | `file://${user.home}/Desktop/spring-cloud/config-repo` | config-server |
| `EUREKA_HOSTNAME` | `localhost` | eureka-server |
