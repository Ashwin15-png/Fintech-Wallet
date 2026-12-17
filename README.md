# FinWallet — Smart Digital Wallet with Automated Micro-Savings

A Spring Boot backend application for **FinWallet**, built with Java, Spring Web MVC, Spring Data JPA, and MySQL, organized into a clean layered architecture.

---

## Tech Stack

- **Language:** Java 21 (`<java.version>17</java.version>` in `pom.xml`)
- **Framework:** Spring Boot `4.0.10`
- **Web & Persistence:** Spring Web MVC, Spring Data JPA (Hibernate)
- **Database:** MySQL `8.0.46` (`finwallet_db`) with `mysql-connector-j`
- **Build Tool:** Maven Wrapper (`mvnw` / `mvnw.cmd`)

---

## Project Architecture

```text
src/main/java/com/learning/projectone/
├── ProjectoneApplication.java   # Application entry point
├── controller/                  # REST controllers (HTTP request/response handling)
│   └── HealthController.java    # GET /api/health
├── service/                     # Business logic & micro-savings orchestration
├── repository/                  # Spring Data JPA repositories
├── entity/                      # JPA domain entities mapped to MySQL tables
├── dto/                         # Request & response data transfer objects
├── config/                      # Application & framework configuration classes
└── exception/                   # Custom exceptions & global exception handlers
```

---

## Application & Request Workflow

Every API request follows the standard layered Spring Boot flow:

```mermaid
flowchart LR
    Client["Client / API Consumer"] --> Controller["Controller Layer\n(REST Endpoints & Validation)"]
    Controller -->|"DTOs"| Service["Service Layer\n(Business Logic)"]
    Service -->|"Entities"| Repository["Repository Layer\n(Spring Data JPA)"]
    Repository --> DB[("MySQL\nfinwallet_db")]
    Controller -.->|"Errors"| Exception["Exception Layer\n(Global Handler)"]
    Service -.->|"Domain Errors"| Exception
    Config["Config Layer"] -.->|"Beans & Setup"| Controller
    Config -.-> Service
```

1. **Controller (`controller/`)** receives HTTP requests, binds/validates input DTOs, and delegates to the service layer.
2. **DTO (`dto/`)** decouples external API payloads from internal database entities.
3. **Service (`service/`)** executes core wallet and automated micro-savings business rules and transaction boundaries.
4. **Repository (`repository/`)** abstracts database operations using Spring Data JPA interfaces.
5. **Entity (`entity/`)** defines the persistent domain models stored in MySQL (`finwallet_db`).
6. **Exception (`exception/`)** centralizes error handling and formats consistent API error responses.
7. **Config (`config/`)** holds Spring configuration beans and cross-cutting setup.

---

## Local Setup & Run Workflow

### 1. Prerequisites

- JDK 21 (or JDK 17+)
- MySQL 8.x running on `localhost:3306` with database `finwallet_db` and user `finwallet_app`

### 2. Configure Database Password

Set the `DB_PASSWORD` environment variable (referenced in `src/main/resources/application.properties`):

**PowerShell:**
```powershell
$env:DB_PASSWORD="your_mysql_password"
```

*(In IntelliJ IDEA, add `DB_PASSWORD=...` under **Run/Debug Configurations → Environment variables**.)*

### 3. Build & Test

```powershell
.\mvnw.cmd clean test
```

### 4. Run the Application

```powershell
.\mvnw.cmd spring-boot:run
```

The server starts on port `8081` (`server.port=8081`).

### 5. Verify Health Endpoint

```http
GET http://localhost:8081/api/health
```

Expected response:

```json
{
  "application": "FinWallet",
  "status": "UP",
  "database": "MySQL Connected"
}
```

---

## Git Development Workflow

1. Pull the latest `main` branch:
   ```bash
   git pull origin main
   ```
2. Create a feature branch for new modules (e.g., `feature/wallet-entity`):
   ```bash
   git checkout -b feature/<name>
   ```
3. Implement changes following the layered package structure (`entity` → `repository` → `dto` → `service` → `controller`).
4. Run tests before committing:
   ```powershell
   .\mvnw.cmd clean test
   ```
5. Commit and push your branch:
   ```bash
   git add .
   git commit -m "feat: describe your change"
   git push -u origin feature/<name>
   ```
