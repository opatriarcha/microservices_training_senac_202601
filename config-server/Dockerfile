FROM maven:3.9.6-eclipse-temurin-17 AS build
WORKDIR /build
# Copy parent pom first (layer cache for deps)
COPY pom.xml /build/pom.xml
COPY config-server/pom.xml /build/config-server/pom.xml
COPY eureka-server/pom.xml /build/eureka-server/pom.xml
COPY api-gateway/pom.xml /build/api-gateway/pom.xml
COPY student-service/pom.xml /build/student-service/pom.xml
COPY course-service/pom.xml /build/course-service/pom.xml
RUN mvn dependency:go-offline -pl config-server -am -q
# Copy source
COPY config-server/src /build/config-server/src
RUN mvn package -pl config-server -am -DskipTests -q

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /build/config-server/target/config-server-1.0.0-SNAPSHOT.jar app.jar
# Copy config-repo into the image so Config Server can read it
COPY config-repo /config-repo
EXPOSE 8888
ENTRYPOINT ["java", "-jar", "app.jar"]
