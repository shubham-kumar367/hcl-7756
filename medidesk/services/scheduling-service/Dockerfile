# syntax=docker/dockerfile:1
FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /app

COPY pom.xml ./
COPY common common
COPY services/api-gateway/pom.xml services/api-gateway/pom.xml
COPY services/auth-service/pom.xml services/auth-service/pom.xml
COPY services/scheduling-service services/scheduling-service
COPY services/billing-service/pom.xml services/billing-service/pom.xml
COPY services/notification-service/pom.xml services/notification-service/pom.xml

RUN --mount=type=cache,target=/root/.m2/repository,sharing=locked \
    mvn -B -pl services/scheduling-service -am -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN apk add --no-cache wget
COPY --from=build /app/services/scheduling-service/target/*-SNAPSHOT.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "app.jar"]
