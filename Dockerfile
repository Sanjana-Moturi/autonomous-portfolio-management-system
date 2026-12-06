FROM maven:3.9.11-eclipse-temurin-21 AS build

WORKDIR /workspace

COPY src/backend/pom.xml ./pom.xml
COPY src/backend/src ./src

RUN mvn -B clean package -DskipTests

FROM eclipse-temurin:21-jre@sha256:6685f53f44eb3e4878625c6995e05384066e9d400df2eb18fcc7888740492ec7

WORKDIR /app

COPY --from=build /workspace/target/portfolio-engine-1.0.0.jar app.jar

EXPOSE 8080

ENV DB_URL=jdbc:postgresql://database:5432/portfolio

ENTRYPOINT ["java", "-jar", "app.jar"]
