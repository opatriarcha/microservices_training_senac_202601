FROM maven:3.9.6-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml /build/pom.xml
COPY config-server/pom.xml /build/config-server/pom.xml
COPY eureka-server/pom.xml /build/eureka-server/pom.xml
COPY api-gateway/pom.xml /build/api-gateway/pom.xml
COPY student-service/pom.xml /build/student-service/pom.xml
COPY course-service/pom.xml /build/course-service/pom.xml
RUN mvn dependency:go-offline -pl api-gateway -am -q
COPY api-gateway/src /build/api-gateway/src
RUN mvn package -pl api-gateway -am -DskipTests -q

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /build/api-gateway/target/api-gateway-1.0.0-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
