# Compliance audit

The pages refer to the supplied official assignment PDFs. PASS indicates source and test or live evidence for the implemented behavior. Submission actions remain the owner's responsibility. Lab 03 intentionally supersedes Lab 02's unpaginated collection return types.

| PDF / page | Requirement | Implementation evidence | Verification evidence | Status |
|---|---|---|---|---|
| 02 / 1 | Spring Boot application and two modules in the required package | VolunteerShiftHubApplication, controllers, services, repositories | Application startup and MVC tests | PASS |
| 02 / 1 | Persist organizer name, email, mission and causes with generated ID and unique email | OrganizerProfile, identity ID, unique lower-email index | EmailUniquenessPostgresIT | PASS |
| 02 / 1 | Persist shift title, meeting description, tags and required organizer; one organizer may own many shifts | VolunteerShift.owner, OrganizerProfile.shifts, owner_id foreign key | PostgreSQL integration and live creation | PASS |
| 02 / 1 | Create sample records, search tags and look up owner | Profile and listing routes | Live isolated equivalents and collection run | PASS |
| 02 / 2 | Organizer controller routes and create, findAll, findById, replace, patch, searchByTag names | OrganizerProfileController | OrganizerProfileModuleTest, PaginationControllerTest, Newman | PASS |
| 02 / 2 | Listing controller routes and corresponding names including findByOwnerId | VolunteerShiftController | VolunteerShiftModuleTest, Newman | PASS |
| 02 / 2 | Create 201, reads/updates 200, invalid 400, missing 404, duplicate 409 | Controllers and GlobalExceptionHandler | GlobalExceptionHandlerTest, Newman | PASS |
| 02 / 2 | Empty searches and owner lists succeed | Page DTOs with empty content | PaginationPostgresIT, Newman; paginated representation supersedes old arrays | PASS |
| 02 / 3 | Services expose CRUD, search and owner lookup; map DTOs and preserve IDs | Both services and response records | Module tests, Newman | PASS |
| 02 / 3 | Separate CreateRequest, ReplaceRequest, PatchRequest and Response; entities remain internal | dto package and service mappings | Module tests and response assertions | PASS |
| 02 / 4 | JpaRepository interfaces, email lookup, distinct tag queries and owner lookup | Both repositories, bound tag parameters, findByOwner_Id | PostgreSQL integration tests | PASS |
| 02 / 4 | Full-tag case-insensitive search, distinct results, existing owner check | JPQL and owner resolution | PaginationPostgresIT, Newman | PASS |
| 02 / 4 | CRUD, update semantics, errors and restart persistence | Services and controllers | Module tests, live restart verification | PASS |
| 02 / 4 | Repository, setup, examples, verification and collection | README and Postman collection | Newman and schema validation | PASS |
| 02 / 4 | Instructor access and submission form | Owner action required | Access and form not checked | UNVERIFIED |
| 03 / 1 | Preserve base package, entrypoint, modules and routes | Application and both controllers | Startup and module tests | PASS |
| 03 / 1 | Validation starter and Jakarta field and nested validation on all writes | pom.xml, six request DTOs, @Valid | Module and handler tests | PASS |
| 03 / 1 | Names/titles 2â€“100, email valid â‰¤254, mission/description 5â€“1000 | DTO constraints and TrimmedSizeValidator | Boundary tests and validation scenarios | PASS |
| 03 / 1 | Required arrays 0â€“10; nonblank tags 1â€“40; positive required owner ID | DTO constraints | Module tests, Newman validation | PASS |
| 03 / 1 | PATCH omission, null rejection, empty object and clearing arrays | Presence flags and Jackson null rejection | Module and handler tests, Newman | PASS |
| 03 / 2 | Required controller method names and route bindings | Both controllers | Module and pagination tests, Newman | PASS |
| 03 / 2 | Positive IDs, required trimmed tags, parameter validation and malformed requests | Controller constraints, strict Jackson configuration, advice | GlobalExceptionHandlerTest, RequestJsonConfigurationTest, Newman | PASS |
| 03 / 2 | Unknown valid owner returns 404 | VolunteerShiftService.requireOwner | Module tests, Newman | PASS |
| 03 / 3 | Page DTOs expose content, page, size, totalElements, totalPages, first and last | Both page response records | PaginationPostgresIT, Newman | PASS |
| 03 / 3 | Five collection methods return page DTOs; page 0 and size 10 defaults, bounds 0 and 1â€“100 | Controllers, services, PageQueries | PaginationControllerTest, Newman | PASS |
| 03 / 3 | Out-of-range 200, correct totals and empty result flags | Page DTO mapping | PaginationPostgresIT, Newman | PASS |
| 03 / 4 | Page and filter in database; ascending ID, distinct counts, owner filtering | Pageable repositories and JPQL count queries | PaginationPostgresIT | PASS |
| 03 / 4 | Four runtime exceptions with 404, 409 and 400 mappings | exception package | CustomExceptionsTest, GlobalExceptionHandlerTest | PASS |
| 03 / 4 | Database email uniqueness, translate duplicates, rollback failed changes | LOWER(email) unique index, saveAndFlush and targeted translation | EmailUniquenessPostgresIT including concurrent inserts and failed update | PASS |
| 03 / 5 | ErrorResponse status, message, path and errors | ErrorResponse record | GlobalExceptionHandlerTest, Newman | PASS |
| 03 / 5 | RestControllerAdvice and named handlers for four business exceptions | GlobalExceptionHandler | GlobalExceptionHandlerTest | PASS |
| 03 / 5 | Body and parameter validation with field details | handleBodyValidation and handleParameterValidation overloads | GlobalExceptionHandlerTest, Newman | PASS |
| 03 / 5 | Malformed body, wrong types and missing parameters | handleMalformedRequest | GlobalExceptionHandlerTest, Newman | PASS |
| 03 / 5 | Unexpected 500 with exact safe message, empty errors and server logging | catchAll and internal | Simulated exception in GlobalExceptionHandlerTest | PASS |
| 03 / 5 | Preserve framework HTTP statuses and headers | handleFrameworkError and frameworkResponse | Handler tests and Newman 404, 405, 406, 415 | PASS |
| 03 / 5 | Verify CRUD, invalid writes, pagination, empty results, conflicts and malformed requests | Automated tests and Postman collection | 49 unit/controller, 5 PostgreSQL tests; Newman 180 assertions | PASS |
| 03 / 5 | Push setup instructions and updated collection | README, collection and Git remote | Verify final pushed hash after commit | PASS |
| 03 / 5 | Submit full name, SST email, roll number, repository and full commit hash in form | Owner action required | Form not submitted | UNVERIFIED |

The Postman run creates isolated records. The audit removed its own generated records after execution. Ordinary collection runs retain their records unless an authorized operator cleans them up. The database account must be able to manage the schema and unique index.
