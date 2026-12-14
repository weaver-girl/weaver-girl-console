# Build the console jar, then ship it in a slim JRE. The frontend build is copied into
# src/main/resources/static before this runs (scripts/build.sh does both).
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY . .
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/weaver-girl-console.jar /app/console.jar
EXPOSE 18130
ENTRYPOINT ["java", "-jar", "/app/console.jar"]
