# Production image; see docs/DEPLOY.md. Build from this folder: docker build -t tutoring-identity-service .
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
# The tests run in CI (.github/workflows/ci.yml), not here.
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre-noble
# mysqldump (mysql-client) makes the Admin's backups; curl is for the health check in deploy/compose.yml
RUN apt-get update && apt-get install -y --no-install-recommends curl mysql-client && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 10001 app && mkdir -p /app/backups && chown app /app/backups
WORKDIR /app
COPY --from=build /src/target/*.jar app.jar
USER app
ENV SPRING_PROFILES_ACTIVE=prod
# Heap at most 60% of the container's memory limit; restart instead of limping on after running out of memory.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
