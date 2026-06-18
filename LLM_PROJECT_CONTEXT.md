# IBMEC Research Stars - LLM Project Context

Use this document to understand the project quickly before making changes.

## High-Level Summary

IBMEC Research Stars is a full-stack application for managing academic research publications from professors.

The system has two actors:

- `PROFESSOR`: registers, manages their own publications, views their own ranking.
- `ADMIN`: approves professors, manages professors/courses/publications, validates publications, views rankings and course compliance dashboards.

The central business rule is MEC/CAPES compliance:

- A professor is compliant when they have at least 9 validated publications in the last 3 years.
- Only `VALIDATED` publications count.
- Only `APPROVED` professors count in course compliance reports.
- The 3-year window is rolling from the current date, based on `publicationDate`.

## Branch And Environment

Current working branch:

```bash
requisitos-thiago
```

Expected runtime:

- Java 21
- Maven
- Node.js 18+
- npm

Known installed versions in this workspace:

- Java `21.0.11`
- Maven `3.8.7`
- Node `18.19.1`
- npm `9.2.0`

## Repository Layout

```text
.
├── pom.xml
├── Requisitos.md
├── Dockerfile
├── docker-compose.yml
├── docker-compose.prod.yml
├── data/
├── scripts/
├── src/
│   ├── main/
│   │   ├── java/br/com/ibmec/researchstars/
│   │   └── resources/
│   │       ├── application.yml
│   │       └── db/migration/
│   └── test/
│       └── java/br/com/ibmec/researchstars/
└── frontend/
    ├── package.json
    ├── vite.config.ts
    └── src/
```

## Backend Stack

Backend is a Java 21 Spring Boot API.

Main technologies:

- Spring Boot 3.3.5
- Spring Web
- Spring Security
- Spring Data JPA
- Bean Validation
- H2 file database for local development
- Flyway migrations
- JWT authentication with `jjwt`
- Swagger/OpenAPI via `springdoc-openapi`
- JUnit 5, Mockito, AssertJ, Spring Security Test

Main app entry point:

```text
src/main/java/br/com/ibmec/researchstars/ResearchStarsApplication.java
```

Main config:

```text
src/main/resources/application.yml
```

Default backend URL:

```text
http://localhost:8080/api/v1
```

## Frontend Stack

Frontend is a React SPA.

Main technologies:

- React 18
- TypeScript
- Vite
- Material UI
- MUI Data Grid
- React Router
- TanStack Query
- Axios
- React Hook Form
- Zod
- notistack

Default frontend URL:

```text
http://localhost:5173
```

Default API base URL:

```text
http://localhost:8080/api/v1
```

Can be overridden with:

```text
VITE_API_BASE_URL
```

## Domain Model

### User

Authentication identity.

Fields:

- `id`
- `email`
- `passwordHash`
- `role`: `ADMIN` or `PROFESSOR`

### Professor

Professor profile linked to a user.

Fields:

- `id`
- `userId`
- `name`
- `email`
- `matricula`
- `lattesNumber`
- `status`: `PENDING` or `APPROVED`
- `courseIds`
- `createdAt`

Rules:

- Professors self-register as `PENDING`.
- Admin approves professor, changing status to `APPROVED`.
- Only approved professors count in compliance reports and rankings.

### Course

Academic course managed by admin.

Fields:

- `id`
- `name`
- `code`

Rules:

- Course `code` is unique.
- Professors can belong to multiple courses.

### Publication

Research publication owned by one professor.

Fields:

- `id`
- `title`
- `link`
- `publicationDate`
- `professorId`
- `status`: `PENDING`, `VALIDATED`, or `REJECTED`
- `validatedByUserId`
- `validatedAt`
- `createdAt`

Rules:

- New publications start as `PENDING`.
- Only `VALIDATED` publications count toward ranking/compliance.
- Editing a `VALIDATED` publication resets it to `PENDING`.
- Link is required and must be a valid URL.

## Database

Local database:

```text
jdbc:h2:file:./data/researchstars;AUTO_SERVER=TRUE
```

Flyway migrations:

```text
src/main/resources/db/migration/V1__init_schema.sql
src/main/resources/db/migration/V2__seed_admin.sql
```

Admin seed behavior:

- `DataInitializer` creates `admin@ibmec.br` with password `admin123` at runtime if missing.
- `V2__seed_admin.sql` is only a placeholder to keep Flyway migration sequence.

Tracked H2 files under `data/` may change when the backend starts. Restore them after local verification if they appear in `git status`:

```bash
git restore data/researchstars.lock.db data/researchstars.mv.db
```

## Package Structure

Backend packages:

```text
auth/          Authentication, JWT security, login/register
common/        Shared config and exceptions
course/        Course entity, controller, service, repository, mapper, DTOs
professor/     Professor entity, controller, service, repository, mapper, DTOs
publication/   Publication entity, controller, service, repository, mapper, DTOs
ranking/       Ranking controller/service/DTOs
report/        Course compliance report controller/service/DTOs
user/          User entity/repository
```

Expected layering:

```text
Controller -> Service -> Repository
DTO <-> Mapper <-> Entity
```

Controllers should stay thin. Business rules belong in services. Repositories should only handle persistence/query access.

## Main API Endpoints

Base path:

```text
/api/v1
```

Auth:

- `POST /auth/register`
- `POST /auth/login`

Professors:

- `GET /professors`
- `GET /professors/{id}`
- `GET /professors/me`
- `POST /professors/{id}/approve`
- `PATCH /professors/{id}`
- `DELETE /professors/{id}`
- `GET /professors/{id}/publications`

Publications:

- `GET /publications`
- `GET /publications/me`
- `GET /publications/{id}`
- `POST /publications`
- `PATCH /publications/{id}`
- `POST /publications/{id}/validate`
- `POST /publications/{id}/reject`
- `DELETE /publications/{id}`

Courses:

- `GET /courses`
- `POST /courses`
- `PATCH /courses/{id}`
- `DELETE /courses/{id}`

Reports:

- `GET /reports/course-compliance`

Rankings:

- `GET /rankings`
- `GET /rankings/me`

## Frontend Routes

Public:

- `/login`
- `/register`

Professor:

- `/me`
- `/me/publications`
- `/me/ranking`

Admin:

- `/admin/dashboard`
- `/admin/professors`
- `/admin/professors/:id`
- `/admin/publications`
- `/admin/courses`
- `/admin/ranking`

## Important Backend Classes

Authentication/security:

```text
auth/AuthController.java
auth/AuthService.java
auth/SecurityConfig.java
auth/JwtAuthenticationFilter.java
auth/AppUserDetails.java
auth/AppUserDetailsService.java
professor/JwtService.java
```

Professor:

```text
professor/Professor.java
professor/ProfessorController.java
professor/ProfessorService.java
professor/ProfessorRepository.java
professor/ProfessorSpecifications.java
professor/mapper/ProfessorMapper.java
```

Publication:

```text
publication/Publication.java
publication/controller/PublicationController.java
publication/service/PublicationService.java
publication/repository/PublicationRepository.java
publication/mapper/PublicationMapper.java
```

Course:

```text
course/Course.java
course/CourseController.java
course/CourseService.java
course/CourseRepository.java
course/mapper/CourseMapper.java
```

Ranking/report:

```text
ranking/controller/RankingController.java
ranking/service/RankingService.java
report/controller/ReportController.java
report/service/ReportService.java
```

## Important Frontend Files

Routing and bootstrap:

```text
frontend/src/main.tsx
frontend/src/App.tsx
```

Authentication:

```text
frontend/src/auth/AuthProvider.tsx
frontend/src/auth/guards.tsx
```

API layer:

```text
frontend/src/api/httpClient.ts
frontend/src/api/types.ts
frontend/src/api/authService.ts
frontend/src/api/professorService.ts
frontend/src/api/publicationService.ts
frontend/src/api/courseService.ts
frontend/src/api/reportService.ts
```

Feature pages:

```text
frontend/src/features/auth/
frontend/src/features/professor/
frontend/src/features/admin/
```

## Development Rules

Follow TDD for backend changes:

1. Write or update a failing JUnit test first.
2. Implement the smallest fix.
3. Refactor only after tests pass.
4. Run focused tests.
5. Run the full backend test suite.
6. Run frontend build if API contracts or frontend code changed.
7. Start the app and manually verify the affected flow.

Clean code rules:

- Keep functions atomic and focused.
- Each function should do one thing.
- Each test should verify one behavior.
- Use clear names.
- Avoid broad, unrelated refactors.
- Follow KISS and DRY.
- Prefer specific exceptions over raw `RuntimeException`.
- Do not expose JPA entities directly from API endpoints.
- Keep DTO mapping isolated.

## Recommended Quality Tooling

Current project does not yet enforce the full recommended stack.

Suggested Java quality tools:

- Spotless with `google-java-format`: automatic formatting.
- Checkstyle: naming/import/style conventions.
- SpotBugs: likely bug detection.
- PMD: smells, complexity, duplication.
- JaCoCo: test coverage.
- ArchUnit: enforce layered architecture.

Pragmatic minimum:

- Spotless
- Checkstyle
- SpotBugs
- JaCoCo

Optional:

- Error Prone
- SonarLint locally
- SonarQube in CI

## Verification Commands

Backend full test suite:

```bash
mvn -Dmaven.repo.local=/tmp/irs-m2 test
```

Backend package without tests:

```bash
mvn -Dmaven.repo.local=/tmp/irs-m2 -Dmaven.test.skip=true package
```

Backend startup:

```bash
mvn -Dmaven.repo.local=/tmp/irs-m2 -Dmaven.test.skip=true spring-boot:run
```

Backend startup on alternate port:

```bash
mvn -Dmaven.repo.local=/tmp/irs-m2 -Dmaven.test.skip=true -Dspring-boot.run.arguments=--server.port=8081 spring-boot:run
```

Frontend build:

```bash
cd frontend
npm run build
```

Frontend dev server:

```bash
cd frontend
npm run dev
```

Docker dev:

```bash
docker compose up
```

## Current Known Issues / Gaps

Do not include the public `GET /courses` behavior as a gap; leave it as-is unless explicitly asked.

### 1. Publication Ownership Leak

`GET /publications/{id}` allows any professor to read any publication by ID.

Expected behavior:

- Admin can read any publication.
- Professor can read only their own publication.
- Other professors should receive `403`.

### 2. Auth Validation Is Incomplete

`RegisterRequest` and `LoginRequest` lack Bean Validation annotations.

`AuthController` does not use `@Valid` on auth request bodies.

Expected behavior:

- Invalid auth payloads should return consistent `400` validation responses.

### 3. Error Format Is Inconsistent

Only professor exceptions use a custom scoped handler.

Expected behavior:

- A global `@RestControllerAdvice` should standardize API errors across auth, professor, publication, course, ranking, and report modules.

### 4. Frontend / Backend Contract Mismatches

Course compliance:

- Frontend expects `compliantProfessors`.
- Backend returns `totalCompliantProfessors`.

Admin publications:

- Frontend expects `professorName`.
- Backend returns only `professorId`.

Professor publications detail:

- Frontend service expects `Publication[]` or `Page<Publication>`.
- Backend returns `{ professorId, publications }`.

### 5. Backend Tests Are Stale

`RankingServiceTest` does not compile.

Known compile failures:

- Calls `getRanking(PageRequest)`, but service has `getRanking()`.
- Calls `getValidatedPublications()`, but DTO exposes `getValidatedPublicationsLast3Years()`.
- Calls `getPosition()`, but DTO exposes `getRank()`.

This blocks `mvn test`.

### 6. Quality Tooling Missing

The requirements mention or recommend JaCoCo, Spotless, Checkstyle, SpotBugs, PMD, Testcontainers, and ArchUnit.

Current Maven config does not enforce these yet.

### 7. Publication Validation Does Not Recheck URL

Create/update DTOs validate URL format, but `PublicationService.validate(...)` does not independently validate the stored link before marking a publication as `VALIDATED`.

Expected behavior:

- Validation should fail if the stored link is blank or invalid.

## Current Verification State

At the time this document was created:

- Frontend dependencies are installed.
- `npm run build` passes.
- Java 21 and Maven are installed.
- Backend packages successfully when tests are skipped.
- Backend starts successfully on port `8080` when that port is free.
- `mvn test` fails because `RankingServiceTest` is stale and does not compile.

## Notes For Future LLM Agents

Before making changes:

- Read `Requisitos.md`.
- Read the relevant controller, service, repository, DTO, mapper, and tests.
- Fix tests first when possible.
- Keep the branch clean.
- Do not commit local-only files such as `AGENTS.md` or `requisitos-gaps.local.md`.

After making changes:

- Run relevant focused tests.
- Run `mvn -Dmaven.repo.local=/tmp/irs-m2 test`.
- Run `npm run build` if frontend/API contracts changed.
- Start the backend and check the affected flow.
- Restore tracked H2 database files if startup modifies them.
