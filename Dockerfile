# syntax=docker/dockerfile:1
# Legacy stack: Spring Boot 2.3 / Spring Cloud Hoxton / Java 11 with real Ribbon + Zuul.
FROM maven:3.8.6-openjdk-11-slim AS build
WORKDIR /workspace
COPY pom.xml .
COPY config-server/pom.xml config-server/pom.xml
COPY eureka-server/pom.xml eureka-server/pom.xml
COPY zuul-proxy/pom.xml zuul-proxy/pom.xml
COPY labwork-service/pom.xml labwork-service/pom.xml
COPY bars-service/pom.xml bars-service/pom.xml
COPY client/pom.xml client/pom.xml
RUN mvn -B -q -DskipTests dependency:go-offline || true
COPY . .
RUN mvn -B -DskipTests package

FROM eclipse-temurin:11-jre AS config_server
WORKDIR /app
COPY --from=build /workspace/config-server/target/config-server.jar app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

FROM eclipse-temurin:11-jre AS eureka_server
WORKDIR /app
COPY --from=build /workspace/eureka-server/target/eureka-server.jar app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

FROM eclipse-temurin:11-jre AS zuul_proxy
WORKDIR /app
COPY --from=build /workspace/zuul-proxy/target/zuul-proxy.jar app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

FROM eclipse-temurin:11-jre AS labwork_service
WORKDIR /app
COPY --from=build /workspace/labwork-service/target/labwork-service.jar app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

FROM eclipse-temurin:11-jre AS bars_service
WORKDIR /app
COPY --from=build /workspace/bars-service/target/bars-service.jar app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

FROM eclipse-temurin:11-jre AS client_app
WORKDIR /app
COPY --from=build /workspace/client/target/client.jar app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
