# Nexora Banking API

A production-oriented banking backend built with Java and Spring Boot, focused on secure authentication, wallet management, financial transaction integrity, and reliable API development.

## Overview

Nexora is a banking application designed to demonstrate how modern financial applications can manage users, wallets, and financial transactions through a secure backend API.

The project focuses on backend engineering principles such as separation of concerns, database consistency, secure access control, validation, and maintainable application architecture.

## Technology Stack

| Category | Technology |
|---|---|
| Language | Java 21 |
| Backend Framework | Spring Boot 3.5.16 |
| Database | PostgreSQL |
| ORM | Spring Data JPA / Hibernate |
| Security | Spring Security |
| Authentication | JWT |
| Database Migrations | Flyway |
| API Documentation | Springdoc OpenAPI |
| PDF Support | Apache PDFBox |
| Object Mapping | MapStruct |
| Boilerplate Reduction | Lombok |
| Build Tool | Maven |
| Testing | JUnit, Spring Boot Test, Mockito-related testing support, Testcontainers |

## Architecture

Nexora follows a layered backend architecture to separate responsibilities and improve maintainability.

```text
Client / Frontend
       |
       v
REST Controllers
       |
       v
Service Layer
       |
       v
Repository Layer
       |
       v
PostgreSQL Database
```

### Architectural Layers

**Controller Layer**
- Receives HTTP requests.
- Validates incoming request data.
- Returns appropriate HTTP responses.

**Service Layer**
- Contains business logic.
- Coordinates application operations.
- Enforces banking rules and transaction workflows.

**Repository Layer**
- Handles database communication.
- Retrieves and persists application data.

**Entity Layer**
- Defines database-backed application models.

**DTO Layer**
- Defines the data structures used for API requests and responses.

## Key Engineering Areas

Document each feature here with its actual implementation:

- User authentication and access control.
- Wallet and financial transaction management.
- Database transaction management.
- Transaction history and filtering.
- Payment provider integration, where implemented.
- Account statement generation, where implemented.

## Prerequisites

Before running Nexora, install:

- Java Development Kit (JDK) 21.
- PostgreSQL.
- Git.
- Docker (optional, for containerized dependencies).

## Getting Started

### 1. Clone the repository

```bash
git clone https://github.com/Ifeanyisunday/NEXORA.git

cd NEXORA
```

### 2. Configure the database

Create a PostgreSQL database named:

```text
nexoradb
```

Create a dedicated database user and password for local development.

### 3. Configure environment variables

Copy `.env.example` to `.env` and configure the values.

Example:

```env
DB_URL=jdbc:postgresql://localhost:5432/nexoradb
DB_USERNAME=your_database_username
DB_PASSWORD=your_database_password

JWT_SECRET=your_generated_secret

TEST_DB_URL=jdbc:postgresql://localhost:5432/nexora_test
TEST_DB_USERNAME=your_test_database_username
TEST_DB_PASSWORD=your_test_database_password
TEST_JWT_SECRET=your_test_jwt_secret
```

Never commit actual credentials, database passwords, or JWT secrets to GitHub.

Note: Export these values into your environment when running locally unless the application has been configured to load `.env` files automatically.

### 4. Run the application

On Windows PowerShell:

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/nexoradb"
$env:DB_USERNAME="your_database_username"
$env:DB_PASSWORD="your_database_password"
$env:JWT_SECRET="your_generated_secret"

.\mvnw.cmd spring-boot:run
```

### 5. Build the application

```powershell
.\mvnw.cmd clean package
```

## API Documentation

Nexora includes Springdoc OpenAPI for API documentation.

When the application and OpenAPI configuration are running, the Swagger UI is typically available at:

```text
http://localhost:8080/swagger-ui/index.html
```

Confirm the configured server port and documentation settings before using this URL.

## Testing

Nexora includes automated testing dependencies to support application quality and reliability.

Run the test suite:

```powershell
.\mvnw.cmd test
```

Build the project and execute tests:

```powershell
.\mvnw.cmd clean verify
```

Testing should cover:

- Business logic.
- Request validation.
- Authentication and authorization.
- Wallet operations.
- Financial transaction behaviour.
- Database interactions.
- Failure scenarios.

Only report test counts and coverage figures from actual test results.

## Engineering Principles

The project emphasizes:

- Separation of concerns.
- Secure API development.
- Database consistency.
- Input validation.
- Maintainable code.
- Automated testing.
- Reliable financial operations.

## Future Improvements

Potential areas for further development include:

- Improved observability and monitoring.
- Advanced concurrency testing.
- Stronger financial reconciliation.
- CI/CD automation.
- Containerized deployment.
- Performance optimization.

## Author

**Ifeanyi Sunday**

Software Engineer | Backend Engineering | Cloud Computing

GitHub: https://github.com/Ifeanyisunday
