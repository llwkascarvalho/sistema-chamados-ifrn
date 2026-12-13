FROM maven:3.9-eclipse-temurin-21-jammy AS build
WORKDIR /app

COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

COPY --from=build /app/target/*.jar app.jar
COPY docker-entrypoint.sh /app/docker-entrypoint.sh
USER 10001:10001
EXPOSE 8080

ENTRYPOINT ["sh", "/app/docker-entrypoint.sh"]
