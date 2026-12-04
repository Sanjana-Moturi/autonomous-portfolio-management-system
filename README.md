# Autonomous Portfolio Management System

**Yubi Engineering Campus Challenge - Problem 5**

## Overview
A portfolio management backend built with Java 21, Spring Boot and PostgreSQL using a modular monolith architecture.

## Technology Stack
- Java 21
- Spring Boot 3.5.16
- Maven
- PostgreSQL 16
- Spring Data JPA and Hibernate
- Flyway database migrations
- Spring Web and Spring Security
- Spring Boot Actuator
- JUnit 5, Spring Boot Test and Testcontainers
- Docker and Docker Compose

## Application Modules
- Client: Client information and investment profiles.
- Portfolio: Portfolio operations and valuation.
- Instrument: Financial instrument management.
- Market: Market quotes and market data.
- Risk: Portfolio risk assessment.
- Compliance: Trade proposal evaluation, suitability checks, compliance decisions and violation persistence.

## Project Structure
- Dockerfile: Backend container build.
- docker-compose.yml: Application and PostgreSQL services.
- SUBMISSION.md: Challenge submission document.
- src/backend: Spring Boot application, resources, database migrations and tests.

## Prerequisites
- Java 21
- Docker Desktop with Docker Compose
- Git
The Maven Wrapper is included.

## Run Locally
Run these commands from the repository root to start PostgreSQL:
docker compose up -d database

Then start the backend:
cd src/backend
.\mvnw.cmd spring-boot:run

The backend runs at http://localhost:8080.
Do not start the local backend while the Docker backend is already using port 8080.

Local database settings:
- Database: portfolio
- Username: portfolio_app
- Password: local_dev_password
- Host port: 5433
- Container port: 5432
These credentials are for local development only.

## Run Tests
From src/backend:
.\mvnw.cmd test
.\mvnw.cmd clean package

The project includes unit and integration tests. Testcontainers supports integration testing against PostgreSQL.

## Docker Deployment
Run from the repository root:
docker compose up --build -d

Services:
- PostgreSQL: localhost:5433
- Spring Boot backend: localhost:8080

Check containers and application logs:
docker compose ps
docker compose logs --tail=100 application

Stop the services:
docker compose down

The database volume is retained. To delete the volume and its data, run docker compose down -v.

## Health Check
Open http://localhost:8080/actuator/health.
A healthy application returns HTTP 200 with status UP.

## Database Migrations
Flyway manages versioned SQL files under src/backend/src/main/resources/db/migration/. The current implementation includes four migrations.

## Implementation Notes
- PostgreSQL-backed persistence.
- Version-controlled database migrations.
- Compliance decision and violation persistence.
- Automated unit and integration tests.
- Docker-based local deployment.

This repository documents the implemented backend. Features not present in the source code should not be assumed to be available.

## Submission
See SUBMISSION.md for the challenge submission document.
