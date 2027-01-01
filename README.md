# Volunteer Shift Hub

Volunteer Shift Hub is a Spring Boot REST API for a directory of volunteer organizers and their shift listings. Each listing belongs to one existing organizer. The Lab 02 scope established persisted CRUD, DTOs, tag search and owner lookup. Lab 03 adds request validation, database pagination, custom exceptions and standardized error responses.

## Technology

Java 25, Spring Boot 4.1.2, Spring MVC, Spring Data JPA, Hibernate, Jakarta Bean Validation, PostgreSQL, Lombok, Maven 3.10.0 via Maven Wrapper 3.3.4, JUnit, Mockito and MockMvc.

## Architecture

Controllers bind and validate HTTP requests. Transactional services enforce business rules, resolve owners and map entities to response DTOs. Repositories perform parameterized JPA queries and database pagination. Entities map generated IDs, the organizer-to-listing relationship and tag collections to PostgreSQL. Separate create, replace, patch and response DTOs keep persistence objects outside the API. Four custom exceptions and a global controller advice produce standardized errors.

~~~text
.mvn/wrapper/          Maven wrapper configuration
postman/               Postman collection
docs/                  Compliance audit
src/main/java/edu/sst/volunteershifthub/
  VolunteerShiftHubApplication.java
  config/              Strict JSON configuration
  controller/          REST routes
  dto/                 Requests, responses and validation
  entity/              JPA mappings
  exception/           Business exceptions and global advice
  repository/          JPA queries
  service/             Transactions, pagination and email index initialization
src/main/resources/application.properties
src/test/java/edu/sst/volunteershifthub/  Unit, MVC and PostgreSQL tests
mvnw, mvnw.cmd, pom.xml
~~~

## Prerequisites

Install JDK 25, PostgreSQL and Git. The included Maven Wrapper downloads Maven on first use. Postman Desktop or Newman can run the optional manual API collection.

## PostgreSQL setup

For a new local database, connect to PostgreSQL as an administrator using psql and run the following. Enter the application password at the prompt.

~~~sql
CREATE ROLE volunteer_app LOGIN;
\password volunteer_app
CREATE DATABASE volunteershifthub OWNER volunteer_app;
\c volunteershifthub
GRANT USAGE, CREATE ON SCHEMA public TO volunteer_app;
~~~

The application role must own or have the necessary privileges on existing tables and sequences and be able to create and manage indexes. Coordinate existing database permissions with its administrator. Hibernate uses ddl-auto=update. Back up existing data before running against an established database.

At startup the application creates and verifies a unique index on LOWER(email). Existing case-insensitive duplicates or insufficient permissions cause startup to fail. Resolve duplicates deliberately with the database owner. No records are silently removed.

## Secure configuration

The properties file specifies the local JDBC URL and role, and reads the password from the process environment.

~~~properties
spring.datasource.url=jdbc:postgresql://localhost:5432/volunteershifthub
spring.datasource.username=volunteer_app
spring.datasource.password=${DB_PASSWORD}
spring.jpa.hibernate.ddl-auto=update
~~~

In PowerShell, set the password in the terminal that will run the application or tests. The secure prompt avoids placing the password in command history.

~~~powershell
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Database password' -AsSecureString)).Password
~~~

Override the URL or username when needed with SPRING_DATASOURCE_URL and SPRING_DATASOURCE_USERNAME. Spring Boot does not automatically load .env. If you already keep DB_PASSWORD in an ignored local .env file with a single DB_PASSWORD=value line, load that value into the current process without displaying it.

~~~powershell
$line = Get-Content -LiteralPath .env | Where-Object { $_.StartsWith('DB_PASSWORD=') } | Select-Object -First 1
if (-not $line) { throw 'DB_PASSWORD is missing from .env' }
$env:DB_PASSWORD = $line.Substring(12)
Remove-Variable line
~~~

Never commit credentials or share the local file. Remove the environment variable when finished with the session using Remove-Item Env:DB_PASSWORD.

## Run locally

From the repository root, with the database configured and DB_PASSWORD set in the same terminal

~~~powershell
$env:JAVA_HOME
java -version
javac -version
.\mvnw.cmd clean test package
.\mvnw.cmd spring-boot:run
~~~

The default base URL is http://localhost:8080. On macOS or Linux use ./mvnw with the same arguments.

## API reference

Send JSON bodies with Content-Type application/json. IDs in examples are illustrative. Capture IDs from successful creation responses.

| Method and path | Purpose / input | Success | Relevant errors |
|---|---|---:|---|
| POST /api/profiles | Create profile, full body | 201 | 400, 409 |
| GET /api/profiles | List profiles, page and size | 200 | 400 |
| GET /api/profiles/{id} | Retrieve profile | 200 | 400, 404 |
| PUT /api/profiles/{id} | Replace profile, full body | 200 | 400, 404, 409 |
| PATCH /api/profiles/{id} | Update supplied fields | 200 | 400, 404, 409 |
| GET /api/profiles/search | Search by tag, page and size | 200 | 400 |
| POST /api/listings | Create listing, full body | 201 | 400, 404 |
| GET /api/listings | List listings, page and size | 200 | 400 |
| GET /api/listings/{id} | Retrieve listing | 200 | 400, 404 |
| PUT /api/listings/{id} | Replace listing, full body | 200 | 400, 404 |
| PATCH /api/listings/{id} | Update supplied fields | 200 | 400, 404 |
| GET /api/listings/search | Search by tag, page and size | 200 | 400 |
| GET /api/listings/by-owner/{ownerId} | List an existing owner's listings, page and size | 200 | 400, 404 |

Search requires a tag query parameter, for example /api/profiles/search?tag=environment or /api/listings/search?tag=cleanup. Matching is case-insensitive and compares whole trimmed tags. Results are distinct. A valid owner with no listings gets an empty page.

Profile create and replacement body

~~~json
{
  "organizationName": "River Cleanup Collective",
  "email": "river-team@example.test",
  "mission": "Organizes riverside cleanups",
  "causes": ["environment"]
}
~~~

A profile response adds its generated id. A profile PATCH can be as small as

~~~json
{"mission":"Protect local rivers"}
~~~

Listing create and replacement body

~~~json
{
  "title": "Riverside Sorting Shift",
  "description": "Saturday 09:00 at the east entrance",
  "causeTags": ["cleanup"],
  "ownerId": 1
}
~~~

A listing response adds its generated id and contains ownerId instead of an embedded entity. A listing PATCH can be as small as

~~~json
{"title":"Sunday Sorting Shift"}
~~~

## Validation and update semantics

| Field | Rule |
|---|---|
| organizationName, title | Required on create and replace, nonblank, trimmed length 2â€“100 |
| email | Required on create and replace, valid format, maximum 254 characters |
| mission, description | Required on create and replace, nonblank, trimmed length 5â€“1000 |
| causes, causeTags | Required arrays on create and replace, 0â€“10 entries |
| Individual tags | Nonblank, trimmed length 1â€“40 |
| ownerId | Required on listing create and replace, positive integer referencing an existing profile |
| Search tag | Required, nonblank, trimmed length 1â€“40 |
| page, size | Page at least 0, size 1â€“100 |

PUT replaces all editable fields while retaining the generated ID. PATCH changes only supplied fields. Explicit null is rejected for every PATCH field. An empty object is a valid no-op. An empty tag array clears tags. JSON numbers and booleans are not accepted as strings, and fractional or string owner IDs are rejected.

## Pagination

The five collection routes are profile list and search, listing list and search, and listings by owner. They accept page (default 0) and size (default 10). Results are filtered and paginated in PostgreSQL and ordered by ID ascending. Single-record and write responses remain individual DTOs.

Example page with two matching records

~~~json
{
  "content": [{"id":1,"organizationName":"River Cleanup Collective","email":"river-team@example.test","mission":"Organizes riverside cleanups","causes":["environment"]}],
  "page": 0,
  "size": 1,
  "totalElements": 2,
  "totalPages": 2,
  "first": true,
  "last": false
}
~~~

No matches

~~~json
{"content":[],"page":0,"size":10,"totalElements":0,"totalPages":0,"first":true,"last":true}
~~~

A page beyond the last matching page returns 200 with empty content and the matching totals

~~~json
{"content":[],"page":9,"size":1,"totalElements":2,"totalPages":2,"first":false,"last":true}
~~~

## Error handling

Errors contain status, message, path without the query string, and an errors object. Field and parameter errors use names such as email, page or causeTags[0]. Non-field errors use an empty object.

~~~json
{"status":400,"message":"Request body validation failed","path":"/api/profiles","errors":{"email":"must be a well-formed email address"}}
~~~

~~~json
{"status":404,"message":"Organizer profile not found","path":"/api/profiles/123","errors":{}}
~~~

~~~json
{"status":409,"message":"Email already exists","path":"/api/profiles","errors":{}}
~~~

~~~json
{"status":500,"message":"Internal server error","path":"/api/profiles/1","errors":{}}
~~~

The 500 example is verified with a mocked unexpected exception in the controller test. The cause is logged server-side. The API does not expose its details. Framework statuses such as 405, 406 and 415 are preserved, including the Allow header for 405. An unacceptable response media type may produce an empty body.

The custom exceptions are OrganizerProfileNotFoundException (404), VolunteerShiftNotFoundException (404), DuplicateOrganizerProfileEmailException (409) and InvalidRequestException (400).

## Testing

Run unit and controller tests from the repository root

~~~powershell
.\mvnw.cmd clean test package
~~~

Run PostgreSQL integration tests explicitly with DB_PASSWORD set. These tests use the configured database and require a disposable or appropriately isolated development database with schema privileges.

~~~powershell
.\mvnw.cmd '-Dtest=PaginationPostgresIT,EmailUniquenessPostgresIT' test
~~~

The verified suite contains 49 unit/controller tests and 5 PostgreSQL integration tests, 54 total, with no failures, errors or skips. MockMvc tests use mocked services or repositories. The integration tests exercise real PostgreSQL queries, uniqueness, concurrency and rollback.

## Postman

Import [the collection](postman/Volunteer-Shift-Hub.postman_collection.json) using Postman Import. Start the application, confirm baseUrl is http://localhost:8080, then select Run collection and run all six folders in order. The first request generates a unique run ID, email and tag. Creation requests capture IDs for later requests. Missing-ID probes check for unused IDs.

The collection has 71 saved requests and 180 named tests. The verified Newman run passed all 180 assertions and made 73 HTTP requests including two ID probes. The JSON was validated against the Postman v2.1 schema. Each run creates two profiles and two listings. Use a disposable database or clean up only the records created by that run with an authorized database administrator. There is no DELETE endpoint.

## Scope

Event publishing, capacity enforcement, volunteer signups, cancellations and authentication are outside the implemented scope. See the [compliance audit](docs/compliance-audit.md) for requirement evidence and submission prerequisites.
