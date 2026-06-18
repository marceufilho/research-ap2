# AGENTS.md

Local working instructions for AI/code agents on this project.

This file is intentionally local-only and must not be committed.

## Project Context

IBMEC Research Stars is a Spring Boot backend with a React/Vite frontend.

Backend stack:

- Java 21
- Spring Boot
- Spring Security
- Spring Data JPA
- H2 for local development
- Flyway migrations
- JUnit 5 and Mockito for tests

Frontend stack:

- React
- TypeScript
- Vite
- Material UI
- React Query

## Core Workflow

Use TDD for every code change.

1. Write or update a failing JUnit test first.
2. Implement the smallest code change that makes the test pass.
3. Refactor only after tests pass.
4. Run the relevant focused tests.
5. Run the full backend test suite.
6. Run the frontend build when frontend contracts or UI code are affected.
7. Start the full application and verify the changed flow works.

Do not treat a change as complete until tests and application startup have been checked.

## Verification Commands

Use the local Maven repository under `/tmp` when sandboxed environments cannot write to `~/.m2`.

```bash
mvn -Dmaven.repo.local=/tmp/irs-m2 test
mvn -Dmaven.repo.local=/tmp/irs-m2 -Dmaven.test.skip=true package
mvn -Dmaven.repo.local=/tmp/irs-m2 -Dmaven.test.skip=true spring-boot:run
```

Frontend:

```bash
cd frontend
npm run build
```

If port `8080` is busy, either stop the conflicting process or temporarily run:

```bash
mvn -Dmaven.repo.local=/tmp/irs-m2 -Dmaven.test.skip=true -Dspring-boot.run.arguments=--server.port=8081 spring-boot:run
```

When a backend startup test touches tracked H2 database files, restore them after stopping the app:

```bash
git restore data/researchstars.lock.db data/researchstars.mv.db
```

## Testing Rules

Tests must be atomic.

- Each test should verify one behavior.
- Test names should describe the expected behavior.
- Avoid tests that depend on execution order.
- Avoid broad assertions when precise assertions are possible.
- Prefer service-level tests for business rules.
- Prefer controller tests for HTTP contract, authorization, status codes, and response shape.
- Add integration tests for cross-layer flows when repository/database behavior matters.

Important backend cases to protect:

- Professor registration and approval.
- Publication ownership and authorization.
- Publication validation/rejection.
- Rolling 3-year publication window.
- Ranking order and professor-only ranking visibility.
- Course compliance percentage and counts.
- Error response format.

## Java Development Rules

Follow clean Java and Spring Boot practices.

- Keep functions small and focused on one responsibility.
- Keep classes cohesive.
- Prefer explicit names over abbreviations.
- Do not expose entities directly in API responses.
- Keep mapping logic isolated in mapper classes.
- Keep controllers thin: validate input, delegate to services, return DTOs.
- Keep business rules in services.
- Keep repositories focused on persistence queries.
- Use constructor injection.
- Use transactions at service boundaries.
- Avoid raw `RuntimeException` for expected API errors.
- Prefer specific domain exceptions and consistent error responses.
- Avoid over-engineering. Apply KISS first.
- Avoid duplication. Apply DRY when duplication is real and stable.

## Static Analysis And Formatting

Recommended Java quality stack:

1. Spotless with `google-java-format`
   - Best first choice for automatic formatting.
   - Reduces style discussions and formatting drift.

2. Checkstyle
   - Good for naming, import, formatting, and convention enforcement.
   - Use after Spotless so developers can auto-format before Checkstyle checks.

3. SpotBugs
   - Finds likely bugs such as null issues, bad equals/hashCode, and resource misuse.
   - Add FindSecBugs if security checks are required.

4. PMD
   - Finds code smells, duplication, overly complex methods, unused code, and common bad practices.

5. JaCoCo
   - Enforces coverage thresholds.
   - Start with service-layer coverage targets before enforcing high global coverage.

6. ArchUnit
   - Enforces architecture rules such as controllers not calling repositories directly.

Optional:

- Error Prone for compile-time bug checks.
- SonarLint locally and SonarQube in CI if available.

Preferred minimum for this project:

- Spotless
- Checkstyle
- SpotBugs
- JaCoCo

## Frontend Quality Rules

- Keep API types aligned with backend DTOs.
- Treat TypeScript errors as blockers.
- Use React Query for server state.
- Keep form validation close to forms.
- Keep API calls in `src/api`.
- Do not duplicate backend business rules unless they are only UI hints.
- Backend remains the source of truth for authorization and validation.

## Change Discipline

Before editing:

- Read the relevant controller, service, repository, DTO, mapper, and tests.
- Understand current behavior before changing it.
- Keep edits scoped to the requested fix.

During editing:

- Make the smallest useful change.
- Do not refactor unrelated code.
- Preserve existing public contracts unless the fix requires changing them.
- If backend DTOs change, update frontend API types and affected UI code.

After editing:

- Run focused tests.
- Run `mvn -Dmaven.repo.local=/tmp/irs-m2 test`.
- Run `npm run build` if frontend code or API contracts changed.
- Start the backend and verify the affected flow manually or with a smoke check.
- Restore any tracked generated files changed by local startup.
- Confirm `git status --short --branch`.

## Current Known Blocker

At the time this file was created, `mvn test` fails because `RankingServiceTest` is stale against the current `RankingService` and ranking DTO APIs.

Fix the stale ranking tests before expecting the full backend test suite to pass.
