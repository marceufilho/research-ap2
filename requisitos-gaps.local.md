# Requisitos Gaps - Local Notes

Branch: `requisitos-thiago`

This file is for local planning only and should not be committed.

## 1. Publication Ownership Leak

Any professor can read any publication by ID.

- `GET /api/v1/publications/{id}` allows both `ADMIN` and `PROFESSOR`.
- `PublicationService.findById(Long id)` returns the publication without checking whether the authenticated professor owns it.
- This violates RF-12: professors should view only their own publications.

Expected fix:

- Pass the authenticated principal into the `findById` flow.
- Allow admins to read any publication.
- For professors, return `403` unless `publication.professorId == principal.professorId`.

## 2. Auth DTO Validation Is Missing

`RegisterRequest` and `LoginRequest` do not define Bean Validation rules, and `AuthController` does not use `@Valid`.

Impact:

- Invalid register/login payloads can reach service logic.
- RNF-03 is not fully met.

Expected fix:

- Add validation annotations to auth DTOs.
- Add `@Valid` to auth controller request bodies.
- Return consistent `400` field validation responses.

## 3. Error Response Format Is Inconsistent

Only professor-related exceptions are handled by a scoped `ProfessorExceptionHandler`.

Impact:

- Auth, course, publication, ranking, and report errors may return Spring default error bodies.
- RNF-04 asks for a consistent API error format.

Expected fix:

- Replace the professor-scoped advice with a global `@RestControllerAdvice`.
- Standardize validation, not found, conflict, forbidden, and generic error responses.
- Avoid throwing raw `RuntimeException` for expected API errors.

## 4. Frontend / Backend Contract Mismatches

### Course Compliance

Frontend expects:

- `compliantProfessors`

Backend returns:

- `totalCompliantProfessors`

Impact:

- Admin dashboard can render `undefined / totalApprovedProfessors`.

Expected fix:

- Align the TypeScript type/UI with backend response, or change backend DTO field names.

### Admin Publications

Frontend grid expects:

- `professorName`

Backend publication response returns:

- `professorId`

Impact:

- Admin publications table cannot show the professor name.

Expected fix:

- Include professor name in `PublicationResponse`, or map names client-side from loaded professor data.

### Professor Publications Detail

Frontend service accepts:

- `Publication[]`
- or `Page<Publication>`

Backend returns:

- `{ professorId, publications }`

Impact:

- Admin professor detail publication rendering can break or show empty data.

Expected fix:

- Align frontend service parsing with `ProfessorPublicationsResponse`, or simplify backend response to the expected array/page shape.

## 5. Backend Tests Are Stale

`RankingServiceTest` does not compile against the current service/DTO API.

Current failures:

- Calls `rankingService.getRanking(PageRequest.of(...))`, but service exposes `getRanking()` with no arguments.
- Calls `getValidatedPublications()`, but DTO exposes `getValidatedPublicationsLast3Years()`.
- Calls `getPosition()`, but DTO exposes `getRank()`.

Impact:

- `mvn test` fails at test compilation.

Expected fix:

- Update ranking tests to match current API.
- Then rerun the full test suite and fix any runtime failures.

## 6. Required Quality Tooling Is Missing

The requirements mention or recommend:

- JaCoCo
- Spotless
- Checkstyle
- SpotBugs
- PMD
- Testcontainers
- ArchUnit

Current `pom.xml` only has the core dependencies, Swagger/OpenAPI, and basic test dependencies.

Impact:

- Coverage, style checks, static analysis, architecture checks, and integration test strategy are not enforced.

Expected fix:

- Add a pragmatic minimum first: JaCoCo plus one formatter/linter.
- Add heavier static analysis only if required by the course/project rubric.

## 7. Publication Validation Does Not Recheck URL

Create/update requests validate URLs via DTO annotations, but `PublicationService.validate(...)` does not independently verify the stored link before marking a publication as `VALIDATED`.

Impact:

- If invalid data enters the database by migration/manual edit/bug, admin validation can still mark it valid.
- RF-18 says a publication without a valid link cannot be created nor validated.

Expected fix:

- Validate the stored link in `validate(...)`.
- Return `400` if the link is blank or invalid.

## 8. Startup / Verification Notes

Environment now has:

- Java `21.0.11`
- Maven `3.8.7`

Useful commands:

```bash
mvn -Dmaven.repo.local=/tmp/irs-m2 test
mvn -Dmaven.repo.local=/tmp/irs-m2 -Dmaven.test.skip=true package
mvn -Dmaven.repo.local=/tmp/irs-m2 -Dmaven.test.skip=true spring-boot:run
```

Known verification state:

- Frontend build passes.
- Backend app packages when tests are skipped.
- Backend app starts when port `8080` is free.
- Full backend test suite is blocked by stale ranking test compilation.
