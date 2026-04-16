# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Bank Employee Training Management System (银行员工培训管理系统) — a graduation project with a Spring Boot 2.5.9 backend and Vue 3 + Vite frontend. Three user roles: **SUPER_ADMIN**, **ADMIN**, and **EMPLOYEE**.

## Build & Run Commands

### Backend (springboot/)
```bash
cd springboot
mvn clean package              # Build
mvn spring-boot:run            # Run (port 8888)
mvn test                       # Run all tests
mvn test -Dtest=CourseServiceTest           # Run a single test class
mvn test -Dtest=CourseServiceTest#testMethod # Run a single test method
```

### Frontend (vue/)
```bash
cd vue
npm install        # Install dependencies
npm run dev        # Dev server (port 9999)
npm run build      # Production build
```

### Prerequisites
- Java 8, Maven
- MySQL 8 (database: `bank_training_system`, init: `MySQL/init_database_complete.sql`)
- Redis (localhost:6379, no password)
- Node.js (for Vue frontend)

## Architecture

### Backend — Spring Boot (com.example)
Standard layered architecture: **Controller → Service → Mapper(MyBatis) → MySQL**

- **Authentication**: Spring Security + JWT + Redis. Login sends `username:role` to Spring Security, generates JWT token, stores session in Redis with key `token:{role}:{userId}` (24h TTL). JWT filter (`JwtAuthenticationTokenFilter`) validates on every request.
- **Roles**: `ADMIN` and `EMPLOYEE` are the two base roles stored in DB. `SUPER_ADMIN` is an ADMIN with `isSuper=1`, promoted at login time in the response only (not a separate DB role).
- **API prefix**: All endpoints under `/api/`. Auth endpoints at `/api/auth/` are public; everything else requires JWT.
- **Unified response**: All controllers return `Result<T>` with `{code, msg, data}`. Code 200 = success, 500 = error, 401 = unauthorized.
- **Pagination**: PageHelper (mybatis plugin). Mapper XML files in `resources/mapper/`.
- **Scheduled tasks** (`task/`): `CourseAutoDeactivateTask` — auto-deactivates expired courses. `DatabaseBackupTask` — automated MySQL backup via mysqldump.
- **File storage**: Uploaded files stored in `../files/` relative to springboot dir. DB backups in `../db-backup/`.
- **External services**: Aliyun SMS (dypnsapi) for verification codes, QQ Mail (SMTP) for email notifications.

### Frontend — Vue 3 + Element Plus
- **Router** (`src/router/index.js`): Single Layout wrapper, role-based route guards using `meta.roles`. Token and user info stored in `localStorage`.
- **HTTP client** (`src/utils/request.js`): Axios instance with base URL from `VITE_BASE_URL` env var. Auto-attaches Bearer token. Handles 401 by clearing storage and redirecting to login.
- **Pages** (`src/web/`): All page components live flat in this directory (no subdirectories).
- **Styling**: Element Plus with SCSS customization via `src/css/index.scss`. Auto-import configured for Element Plus components (no manual imports needed).
- **Env files**: `.env.development` → localhost:8888, `.env.production` → needs server IP configured.

### Key Data Entities
Admin, Employee, Course, EmployeeCourse (enrollment), AbsenceRecord, LeaveRequest, Notification, TrainingFile, TrainingCategory, DatabaseBackupConfig.

## Conventions
- Backend uses Lombok for entity boilerplate (but a small number of entities are written manually).
- Password hashing uses BCrypt via Spring Security's `PasswordEncoder`.
- MyBatis mapper XML files are in `resources/mapper/`, not all mappers have XML (some use annotations).
- Tests use JUnit 5 + Mockito. Test files are in `springboot/src/test/java/com/example/`.
