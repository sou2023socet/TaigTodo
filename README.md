# TaigTodo

TaigTodo is a project and ticket management application for teams. It provides
a web workspace for organizing projects, tracking tickets through configurable
workflows, and managing team access with roles and permissions.

## Current capabilities

- **Workspace access:** registration, email verification, sign-in, password
  recovery, and JWT-protected API access.
- **Projects and tickets:** project dashboards and backlogs, ticket creation
  and updates, priorities, assignments, comments, and configurable statuses.
- **Team administration:** member invitations, project access grants, reusable
  roles, permission overrides, and workflow status management.
- **Workspace profiles:** user profile and avatar management.
- **Flexible persistence:** MongoDB, PostgreSQL, or MySQL can be selected for
  the backend.

The currently implemented client is the Angular web application. Other clients
such as Android, Flutter, React, or JavaFX are not included in this repository
layout.

## Typical use cases

- A small product or engineering team can organize work into projects and
  monitor ticket progress on dashboards and backlogs.
- Workspace administrators can assign project access and define roles with
  specific ticket, team, and workflow permissions.
- Teams can configure workflow statuses to match their delivery process.

## Architecture

```mermaid
flowchart LR
    Browser["User browser"] --> Angular["Angular web app"]
    Angular -->|"/api requests"| Spring["Spring Boot REST API"]
    Spring --> Mongo[("MongoDB")]
    Spring --> Postgres[("PostgreSQL")]
    Spring --> MySQL[("MySQL")]
    Spring --> Mail["SMTP email provider"]
```

The backend uses one selected persistence option at runtime; it does not
replicate or migrate data between databases. The Docker Compose configurations
provide local stacks for MongoDB, PostgreSQL, and MySQL.

## Repository layout

| Path | Purpose |
| --- | --- |
| [`Todo-List-Backed/`](./Todo-List-Backed/) | Spring Boot REST API, persistence configuration, Docker Compose files, and backend documentation |
| [`Angular/Todo-List-web-dashboard/`](./Angular/Todo-List-web-dashboard/) | Angular web application and frontend documentation |

For detailed environment variables, database setup, and deployment guidance,
see the [backend README](./Todo-List-Backed/README.md). Frontend-specific setup
and build instructions are in the [web README](./Angular/Todo-List-web-dashboard/README.md).

## Quick start with Docker

Requirements: Docker Desktop with Docker Compose and the project environment
variables configured.

From the project root in PowerShell:

```powershell
Set-Location .\Todo-List-Backed
Copy-Item .env.example .env
```

Edit `.env` and replace the example values. The default stack requires
`JWT_SECRET`, `PROJECT_ACCESS_ENCRYPTION_KEY`, `SMTP_USER`, and
`SMTP_PASSWORD`. Keep real secrets in `.env`; do not commit them.

Start the default MongoDB-backed stack:

```powershell
docker compose up --build -d
```

Open the web app at `http://localhost:4200`. The API listens at
`http://localhost:8080`; health status is available at
`http://localhost:8080/actuator/health`.

To use a relational database instead, start one of these stacks from
`Todo-List-Backed/` with the required database credentials set in `.env`:

```powershell
docker compose -f docker-compose.postgresql.yml up --build -d
docker compose -f docker-compose.mysql.yml up --build -d
```

Stop the selected stack with `docker compose down`. Named database and upload
volumes are retained unless explicitly removed.

## Local development

For local development without Docker, run the backend and frontend separately.
Configure a supported database and backend environment first; see the [backend
README](./Todo-List-Backed/README.md).

```powershell
# Terminal 1: backend
Set-Location .\Todo-List-Backed
mvn spring-boot:run
```

```powershell
# Terminal 2: frontend
Set-Location .\Angular\Todo-List-web-dashboard
npm ci
npm start
```

The Angular development server is available at `http://localhost:4200` and
forwards `/api` requests to the local backend.

## Tests and builds

Run backend tests from `Todo-List-Backed/`:

```powershell
mvn test
```

Run frontend tests and create a production build from
`Angular/Todo-List-web-dashboard/`:

```powershell
npm test -- --watch=false
npm run build
```

## Potential future directions

These are ideas for possible extensions, not committed roadmap items:

- Add a mobile client while continuing to use the existing REST API.
- Add due dates, reminders, and calendar views for time-based planning.
- Add ticket import/export and richer activity history for project handoffs.
- Expand reporting with project-level cycle-time and workload summaries.

