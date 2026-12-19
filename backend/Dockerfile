# The backend image: the Spring Boot jar alone. The SPA is its own image and its own container
# (deploy/frontend/Dockerfile); this one serves JSON only, /api and /actuator.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q -B dependency:go-offline || true
COPY src ./src
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:21-jre
RUN groupadd --system app && useradd --system --gid app --home /app app
WORKDIR /app
COPY --from=build /build/target/weaver-girl-console.jar /app/console.jar
USER app
ENV CONSOLE_PORT=18130 \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -Duser.timezone=UTC"
EXPOSE 18130
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/console.jar"]
