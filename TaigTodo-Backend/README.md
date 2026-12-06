# TaigTodo Backend

Spring Boot REST API for TaigTodo. The same application supports MongoDB,
PostgreSQL, and MySQL. The database is selected at runtime; switching the
selected database does not copy or migrate existing data.

## Requirements

- Java 17 or newer
- Maven 3.9 or newer
- One supported database:
  - MongoDB 7 or newer
  - PostgreSQL 15 or newer
  - MySQL 8 or newer

## Configuration

Copy the example environment file before running locally:

```powershell
Copy-Item .env.example .env
```

Set `DB_TYPE` to `mongodb`, `postgresql`, or `mysql`.

| Database | Required connection setting |
| --- | --- |
| MongoDB | `MONGODB_URI`, for example `mongodb://localhost:27017/taigtodo` |
| PostgreSQL | `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` |
| MySQL | `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` |

Relational JDBC URLs use the standard forms:

```text
jdbc:postgresql://localhost:5432/taigtodo
jdbc:mysql://localhost:3306/taigtodo
```

The correct JDBC driver is selected from `DB_TYPE`. Set
`DB_DRIVER_CLASS_NAME` only when using a compatible custom driver. `JPA_DDL_AUTO`
defaults to `update` in development. The `uat` and `prod` profiles default to
`validate`, so provision the relational schema before deploying there. To
bootstrap a new relational schema, set `JPA_DDL_AUTO=update` for a controlled
initialization, then switch it back to `validate` when the schema is provisioned.

For PostgreSQL and MySQL, `DB_AUTO_CREATE_DATABASE` defaults to `true`. If the
configured database is missing, the backend creates it using `DB_USERNAME` and
`DB_PASSWORD`; that account must have `CREATE DATABASE` permission. Set this
variable to `false` when databases are provisioned outside the application.
MongoDB creates its database and collections on the first write. Database
creation does not bypass the schema rules of `JPA_DDL_AUTO`.

The application needs a private `JWT_SECRET` (at least 32 characters) and a
stable, Base64-encoded 32-byte `PROJECT_ACCESS_ENCRYPTION_KEY`. Generate values
and store them in `.env` or a secret manager; do not commit them. For example:

```powershell
$bytes = New-Object byte[] 48
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
[Convert]::ToBase64String($bytes)
```

Use the output for `JWT_SECRET`. Generate the encryption key with
`openssl rand -base64 32`. Keep the encryption key stable because replacing it
without re-encrypting stored project grants makes those grants unreadable.

SMTP settings (`SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD`,
`SMTP_FROM`) are required for verification emails, sign-in codes, and password
recovery. Set `APP_FRONTEND_URL` to the web application's origin.

## Spring configuration profiles

The five configuration files are in `src/main/resources`:

| File | Purpose |
| --- | --- |
| `application.yml` | Shared settings and database/environment variables |
| `application-dev.yml` | Local development; default profile |
| `application-test.yml` | Test environment defaults |
| `application-uat.yml` | UAT settings; schema validation enabled by default |
| `application-prod.yml` | Production settings; schema validation enabled by default |

Choose a profile with `SPRING_PROFILES_ACTIVE=dev|test|uat|prod`. Database
selection remains independent and uses `DB_TYPE`.

## Start locally

Start the chosen database, configure `.env`, then run from this directory:

```powershell
mvn spring-boot:run
```

To select another profile for a single run:

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=uat"
```

The API listens on `http://localhost:8080`. Health status is available at
`http://localhost:8080/actuator/health`.

### Windows batch scripts

- `start-dev.bat` starts the API with the `dev` profile.
- `build-prod.bat` runs tests and creates the production JAR with Maven.
- `start-prod.bat` runs the built JAR with the `prod` profile.

Set the database and secret environment variables before using `start-prod.bat`.

## Start with Docker

The default Compose file starts MongoDB, the backend, and the Angular app:

```powershell
docker compose up --build -d
docker compose logs -f backend
```

Open the web app at `http://localhost:4200`; the API is at
`http://localhost:8080`. Stop the stack with `docker compose down`. The MongoDB
volume and uploaded profile images are preserved.

Use the relational Compose variants to start the full stack with a local
PostgreSQL or MySQL container:

```powershell
docker compose -f docker-compose.postgresql.yml up --build -d
docker compose -f docker-compose.mysql.yml up --build -d
```

Both require `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`,
`PROJECT_ACCESS_ENCRYPTION_KEY`, and working SMTP settings in `.env`; MySQL
also requires `MYSQL_ROOT_PASSWORD`. These Compose files are for local
development; production should use managed databases, persistent uploads,
TLS, and secret management.

## Build and run for production

Run backend tests and package the executable JAR:

```powershell
mvn clean verify
```

The artifact is `target/todo-backend-0.0.1-SNAPSHOT.jar`. Configure
`SPRING_PROFILES_ACTIVE=prod`, `DB_TYPE`, database credentials, JWT/encryption
keys, SMTP, and `APP_FRONTEND_URL` in the deployment environment, then launch:

```powershell
java -jar target/todo-backend-0.0.1-SNAPSHOT.jar
```

Build the backend container image with:

```powershell
docker build -t taigtodo-backend:latest .
```

For production, terminate TLS at a trusted reverse proxy or provide a protected
keystore using `SSL_ENABLED`, `SSL_KEY_STORE`, and `SSL_KEY_STORE_PASSWORD`.
Keep uploaded profile images on persistent storage. Do not enable sample-data
seeding in production.

## Web application and API

The Angular application is in `../Angular/Todo-List-web-dashboard`. Its
[README](../Angular/Todo-List-web-dashboard/README.md) documents frontend setup
and production builds.

Important endpoints include:

- `/api/auth/**` - registration, email verification, sign-in, and recovery
- `/api/todo/**` - tenant-scoped ticket CRUD, filtering, and comments
- `/api/projects/**` - project summaries, backlog, and settings
- `/api/team/**` - membership, roles, permissions, and workflow status
- `/api/users/me/**` - profile and avatar management

Protected endpoints require `Authorization: Bearer <JWT>`. New registrations
and password sign-ins use email verification codes when configured.
