# Spring Cloud Microservices - Educational Project

A hands-on Spring Cloud microservices project demonstrating service discovery, centralized configuration, API gateway routing, inter-service communication with circuit breakers, and JPA persistence.

## Architecture

```
                        +------------------+
                        |   API Gateway    |
                        |   :8080          |
                        | (Spring Gateway) |
                        +--------+---------+
                                 |
                 lb://student-service    lb://course-service
                        /                         \
          +-------------+               +----------+---------+
          | student-    |               | course-service     |
          | service     |               | :8082              |
          | :8081       |               | (Feign + CB)       |
          | (JPA/H2)    |               | (JPA/H2)           |
          +------+------+               +--------------------+
                 ^                                |
                 |         OpenFeign + Resilience4j
                 +--------------------------------+
                 
          All services register with Eureka and fetch config from Config Server:
          
          +------------------+       +-------------------+
          | Config Server    |       | Eureka Server     |
          | :8888            |       | :8761             |
          | reads from:      |       | (Service Registry)|
          | config-repo/     |       +-------------------+
          +------------------+
```

## Spring Cloud Concepts Demonstrated

| Concept | Component | How |
|---------|-----------|-----|
| Centralized Config | config-server | Reads YAML from local git repo (config-repo/) |
| Service Discovery | eureka-server | All services register; Gateway routes via lb:// |
| API Gateway | api-gateway | Routes /api/students/** and /api/courses/** |
| Client-side LB | api-gateway | lb:// URI prefix with Eureka |
| Inter-service calls | course-service | OpenFeign client calling student-service |
| Circuit Breaker | course-service | Resilience4j + Feign fallback |

## Startup Order

Services must start in this order (each depends on the previous):

### 1. Config Server
```bash
cd config-server
mvn spring-boot:run
# Runs on :8888
# Verify: curl http://localhost:8888/student-service/default
```

### 2. Eureka Server
```bash
cd eureka-server
mvn spring-boot:run
# Dashboard: http://localhost:8761
```

### 3. Student Service
```bash
cd student-service
mvn spring-boot:run
# Runs on :8081
# H2 Console: http://localhost:8081/h2-console
```

### 4. Course Service
```bash
cd course-service
mvn spring-boot:run
# Runs on :8082
# H2 Console: http://localhost:8082/h2-console
```

### 5. API Gateway
```bash
cd api-gateway
mvn spring-boot:run
# Runs on :8080
```

Or build and run all from root:
```bash
mvn clean package -DskipTests
```

## Key URLs

| Service | URL |
|---------|-----|
| Eureka Dashboard | http://localhost:8761 |
| API Gateway | http://localhost:8080 |
| Config Server | http://localhost:8888 |
| Student Service (direct) | http://localhost:8081 |
| Course Service (direct) | http://localhost:8082 |

## API Endpoints

### Via API Gateway (recommended)
```
GET    http://localhost:8080/api/students
POST   http://localhost:8080/api/students
GET    http://localhost:8080/api/students/{id}
DELETE http://localhost:8080/api/students/{id}

GET    http://localhost:8080/api/courses
POST   http://localhost:8080/api/courses
GET    http://localhost:8080/api/courses/{id}
DELETE http://localhost:8080/api/courses/{id}
GET    http://localhost:8080/api/courses/{id}/student   <- cross-service call
```

### Example Requests
```bash
# Create a student
curl -X POST http://localhost:8080/api/students \
  -H "Content-Type: application/json" \
  -d '{"name":"Alice","email":"alice@example.com","age":22}'

# Create a course linked to student id=1
curl -X POST http://localhost:8080/api/courses \
  -H "Content-Type: application/json" \
  -d '{"title":"Math 101","description":"Intro to Calculus","studentId":1}'

# Get course with student info (cross-service Feign call)
curl http://localhost:8080/api/courses/1/student
```

## Running Tests

```bash
# All tests from root
mvn test

# Single module
cd student-service && mvn test
cd course-service  && mvn test
```

Tests run standalone — no Eureka or Config Server required (disabled via @TestPropertySource).

## Project Structure

```
spring-cloud/
├── pom.xml                          <- Parent POM
├── config-repo/                     <- Local git config repository
│   ├── application.yml              <- Shared config for all services
│   ├── student-service.yml
│   └── course-service.yml
├── config-server/                   <- Spring Cloud Config Server (:8888)
├── eureka-server/                   <- Netflix Eureka Server (:8761)
├── api-gateway/                     <- Spring Cloud Gateway (:8080)
├── student-service/                 <- Student CRUD microservice (:8081)
└── course-service/                  <- Course CRUD + Feign client (:8082)
```
