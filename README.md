# Volunteer Shift Hub

Volunteer Shift Hub is a Spring Boot REST API for maintaining organizer profiles and their volunteer opportunities. It brings organizer contact details, missions, and listings into a searchable directory. Each listing belongs to one existing organizer, and an organizer can own multiple listings.

## Technology stack

- Java 25 and Spring Boot 4.1.2
- Spring MVC, Spring Data JPA, Hibernate, and Jakarta Bean Validation
- PostgreSQL for persistence
- Maven Wrapper with Maven 3.10.0
- Lombok for entity accessors and constructors
- JUnit, Mockito, and MockMvc for automated tests

Spring Boot manages the versions of its dependency starters and their transitive libraries.

## Architecture

~~~text
.gitattributes
.gitignore
README.md
.mvn/wrapper/maven-wrapper.properties
mvnw
mvnw.cmd
pom.xml
postman/Volunteer-Shift-Hub.postman_collection.json
src/
  main/
    java/edu/sst/volunteershifthub/
      VolunteerShiftHubApplication.java
      controller/
      service/
      repository/
      entity/
      dto/
    resources/application.properties
  test/java/edu/sst/volunteershifthub/
    OrganizerProfileModuleTest.java
    VolunteerShiftModuleTest.java
~~~

| Package | Responsibility |
|---|---|
| `controller` | Maps HTTP routes and validates request bodies |
| `service` | Applies business rules, resolves owners, and maps DTOs to and from entities |
| `repository` | Provides JPA persistence and search queries |
| `entity` | Maps profiles, listings, relationships, and tag collections |
| `dto` | Defines the request and response data exposed by the API |

There is no custom exception package. Services use Spring's `ResponseStatusException` for missing records, conflicts, and invalid search input.

Both entities use generated identity IDs. A listing has a required many-to-one relationship to its organizer through the `owner_id` foreign key. Organizer causes and listing tags are persisted in separate element-collection tables.

## Database setup

Install PostgreSQL and connect to an administrative database with `psql`. For a new local installation, create a dedicated application login and database. Enter a password when prompted.

~~~sql
CREATE ROLE volunteer_app LOGIN;
\password volunteer_app
CREATE DATABASE volunteershifthub OWNER volunteer_app;
\c volunteershifthub
GRANT USAGE, CREATE ON SCHEMA public TO volunteer_app;
~~~

For an existing database, use an application role with access to the mapped tables and sequences and permission to perform the required schema updates. Coordinate ownership and grants with the database administrator.

The application reads `DB_PASSWORD` from the environment. The properties file supplies the default JDBC URL and username directly. To override them, use Spring's `SPRING_DATASOURCE_URL` and `SPRING_DATASOURCE_USERNAME` environment variables.

Set these in the PowerShell terminal that will launch the application. Replace the example role and connection details with your own.

~~~powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:postgresql://localhost:5432/volunteershifthub'
$env:SPRING_DATASOURCE_USERNAME = 'volunteer_app'
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Database password' -AsSecureString)).Password
~~~

Keep passwords and other credentials out of Git. Hibernate uses `spring.jpa.hibernate.ddl-auto=update`, which updates mapped schema objects on startup. Back up existing data before starting against an established database. This setting does not maintain versioned migrations.

## Run locally

Install JDK 25, set `JAVA_HOME` to the JDK directory, and prepare the database as described above. From the repository root, check the tool versions and start the application.

~~~powershell
$env:JAVA_HOME
java -version
javac -version
.\mvnw.cmd -version
.\mvnw.cmd spring-boot:run
~~~

The default base URL is `http://localhost:8080`. The wrapper downloads its Maven distribution on first use if it is not already cached. On macOS or Linux, use `./mvnw` with the same arguments.

## API reference

Send request bodies as `application/json`. IDs in examples are illustrative. Use the IDs returned by creation.

### Organizer profiles

| Method and path | Purpose | Success | Relevant errors |
|---|---|---|---|
| POST `/api/profiles` | Create a profile | 201 | 400, 409 |
| GET `/api/profiles` | List profiles | 200 | |
| GET `/api/profiles/{id}` | Retrieve a profile | 200 | 404 |
| PUT `/api/profiles/{id}` | Replace editable fields | 200 | 400, 404, 409 |
| PATCH `/api/profiles/{id}` | Update supplied fields | 200 | 400, 404, 409 |
| GET `/api/profiles/search?tag=environment` | Find profiles by complete tag | 200 | 400 |

Example create or replacement body

~~~json
{
  "organizationName": "River Cleanup Collective",
  "email": "river-team@example.test",
  "mission": "Organizes riverside cleanups",
  "causes": ["environment"]
}
~~~

Example single-profile response

~~~json
{
  "id": 1,
  "organizationName": "River Cleanup Collective",
  "email": "river-team@example.test",
  "mission": "Organizes riverside cleanups",
  "causes": ["environment"]
}
~~~

Example PATCH body

~~~json
{"mission":"Protect local rivers"}
~~~

### Volunteer listings

| Method and path | Purpose | Success | Relevant errors |
|---|---|---|---|
| POST `/api/listings` | Create a listing for an existing owner | 201 | 400, 404 |
| GET `/api/listings` | List listings | 200 | |
| GET `/api/listings/{id}` | Retrieve a listing | 200 | 404 |
| PUT `/api/listings/{id}` | Replace editable fields | 200 | 400, 404 |
| PATCH `/api/listings/{id}` | Update supplied fields | 200 | 400, 404 |
| GET `/api/listings/search?tag=cleanup` | Find listings by complete tag | 200 | 400 |
| GET `/api/listings/by-owner/{ownerId}` | Retrieve an owner's listings | 200 | 400, 404 |

Example create or replacement body with an existing owner ID

~~~json
{
  "title": "Riverside Sorting Shift",
  "description": "Saturday 09:00 at the east entrance",
  "causeTags": ["cleanup"],
  "ownerId": 1
}
~~~

Example single-listing response

~~~json
{
  "id": 2,
  "title": "Riverside Sorting Shift",
  "description": "Saturday 09:00 at the east entrance",
  "causeTags": ["cleanup"],
  "ownerId": 1
}
~~~

Example PATCH body

~~~json
{"title":"Sunday Sorting Shift"}
~~~

Collection and search responses are arrays of the corresponding response DTO. Tag searches compare complete tags case-insensitively and return distinct records. An empty search or an existing owner with no listings returns 200 with `[]`. An unknown owner returns 404.

## DTOs, validation, and updates

Each module has separate CreateRequest, ReplaceRequest, PatchRequest, and Response DTOs. Create and replace requests exclude generated IDs. Response DTOs expose public fields and IDs without serializing JPA relationships.

PUT replaces the editable state and preserves the generated ID. Profile mission and causes may be omitted or null on PUT, clearing them to null and an empty list respectively. Listing title, description, causeTags, and ownerId are required on create and replace. Empty tag lists are valid.

PATCH tracks supplied properties. Omitted fields retain their values. An explicit null clears profile mission. Null is rejected for other PATCH fields. A supplied ownerId must be positive and refer to an existing profile.

Organization names, email addresses, titles, descriptions, and individual tags must be nonblank. Email format is validated. Names, email addresses, titles, and tags have a 255-character limit. Mission is limited to 1000 characters and listing description to 2000.

Invalid input returns 400. Missing records and owners return 404. An email already belonging to another organizer returns 409. An organizer may retain its own email during an update.

Email uniqueness is checked case-insensitively by the application. The database's existing unique constraint is case-sensitive. Concurrent requests with differently capitalized addresses can bypass the application check.

## Postman collection

Import [Volunteer-Shift-Hub.postman_collection.json](postman/Volunteer-Shift-Hub.postman_collection.json) into Postman.

1. Start the application with PostgreSQL configured.
2. Open the imported collection and confirm the collection variable `baseUrl` points to `http://localhost:8080`.
3. Leave `profileId`, `listingId`, and `testEmail` empty before running. The scripts populate them during the run.
4. Select **Run collection** and run all requests in their saved order. No Postman environment is required.
5. Review the run summary and individual test results in the Collection Runner.

The collection contains 18 requests in two folders.

| Order | Organizer Profiles |
|---|---|
| 01 | Create organizer and capture ID and generated email |
| 02 | Get all profiles |
| 03 | Get profile by ID |
| 04 | Search profiles by mixed-case tag |
| 05 | Replace profile |
| 06 | Patch profile |
| 07 | Submit invalid profile |
| 08 | Submit duplicate email |
| 09 | Request missing profile |

| Order | Volunteer Listings |
|---|---|
| 01 | Create listing using the captured profile ID |
| 02 | Get listing by ID |
| 03 | Search listings by mixed-case tag |
| 04 | Get listings by owner |
| 05 | Replace listing |
| 06 | Patch listing |
| 07 | Request missing listing |
| 08 | Submit listing with missing owner |
| 09 | Submit invalid owner ID |

Missing-record checks first probe for an unused positive ID using read-only GET requests. The pre-request scripts try up to 20 candidates and fail if they cannot establish an absent ID. A concurrent insert could still race the check. A run creates records in the configured database.

The collection contains 36 named `pm.test()` checks across 18 saved requests. These checks contain 27 `pm.expect()` calls and 18 status assertions. The project owner reported 36 passing checks on an earlier run. The strengthened search checks also verify complete tags and the created record ID. Postman was not executed during this audit.

## Automated testing

Run from the repository root with JDK 25.

~~~powershell
.\mvnw.cmd clean test
~~~

The suite contains 12 tests in `OrganizerProfileModuleTest` and 11 in `VolunteerShiftModuleTest`. JUnit, Mockito, and MockMvc exercise controller routing, validation, service decisions, updates, and error responses using mocked repositories.

These tests do not connect to PostgreSQL. The Java suite was run during this audit. The Postman collection requires a running application and its configured database. Schema validation alone does not verify request execution or persistence across restarts.

## Scope

The API currently supports organizer profiles, volunteer listings, tag searches, and owner lookup. Event publishing, capacity management, volunteer signups, and cancellations are possible future extensions and are not implemented.
