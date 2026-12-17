# Smart Lead Qualification

A Spring Boot API that uses AI to qualify inbound messages as potential leads.

## Prerequisites and setup

- JDK 25 and Maven installed and available on your PATH.
- Groq and Hugging Face tokens with access to their configured models, if using those providers. Copy the example configuration and replace the placeholders with your tokens:

  ```sh
  cp .env-dummy .env
  ```

  Set `GROQ_TOKEN` and `HF_TOKEN` in `.env`. Keep them private: `.env` is ignored by Git; do not commit credentials.

The application tries Groq first using `qwen/qwen3.8-27b`, then Hugging Face using `meta-llama/Llama-3.3-70B-Instruct`, and finally Ollama. The Groq model is configurable in `application.properties`. An absent or blank `GROQ_TOKEN` skips the Groq request; an invalid token triggers fallback. An absent `HF_TOKEN` defaults to an empty value and does not skip the Hugging Face attempt. The example placeholders are not valid tokens.

For an optional local fallback, install Ollama, start its server and pull the configured model:

```sh
ollama serve
# In another terminal:
ollama pull llama3.2:latest
```

The fallback uses `http://localhost:11434/api/generate` and `llama3.2:latest`. If Ollama is already running, just pull the model.

## Run and test

From the project root:

```sh
mvn spring-boot:run
mvn test
```

The tests that run against PostgreSQL need Docker and are skipped without it.

The API listens at `http://localhost:8080/v1/api`.

## Login and roles

Every page and API call needs an account. Each account has one role:

| | `USER` | `ADMIN` | `DEMO` |
| --- | --- | --- | --- |
| Send messages | yes | yes | yes |
| See and edit messages | own | all | all |
| Open a single lead | from own messages | all | all |
| Lead list, edit, delete | no | yes | yes |
| Swagger UI | no | yes | yes |
| Manage users (`/ui/admin/users`) | no | yes | sandbox only |
| H2 console (dev) | no | yes | no |
| Change own password | yes | yes | no |
| Database | primary | primary | **demo** |

The `DEMO` role is the demo account for people who want to try the app before using it for real. It works entirely against a second database filled with fake data, so nothing they change reaches the real data. Accounts they create on the user page are sandbox entries that cannot log in. Their messages do call the real AI providers, which uses your tokens.

The web UI uses a login form at `/login`. The API uses HTTP Basic, so serve it over HTTPS only. An administrator creates accounts, changes roles, sets passwords and disables accounts at `/ui/admin/users`; the affected user has to log in again.

The `dev` profile creates these logins on startup:

| Username | Password |
| --- | --- |
| `admin` | `admin-dev-password` |
| `user` | `user-dev-password` |
| `demo` | `demo-dev-password` |

If `APP_ADMIN_USERNAME` or `APP_ADMIN_PASSWORD` is set (environment or `.env`), it replaces that part of the `admin` login in `dev` too. Use your values in the `admin` examples below.

`prod` creates the administrator from `APP_ADMIN_USERNAME` and `APP_ADMIN_PASSWORD`, and refuses to start when there is no administrator and these are unset. It also creates the demo account when `APP_DEMO_PASSWORD` is set (username `APP_DEMO_USERNAME`, default `demo`). Add any other accounts in the web UI.

These settings only apply when an account is created. To change an existing account's password, use the Users page; editing `.env` has no effect on it. Usernames are case-sensitive.

## API

| Method | Route | Description |
| --- | --- | --- |
| POST | `/messages` | Store and qualify a message; optionally create a lead. |
| GET | `/messages` | List stored messages (users: their own). |
| PUT | `/messages/{id}` | Replace the text and sender email of a message (users: their own). The message is not analysed again. |
| GET | `/leads` | List qualified leads. |
| GET | `/leads/{leadId}` | Retrieve a lead by numeric ID (users: leads from their own messages). |

Examples (run with the application running):

```sh
curl -u user:user-dev-password -i -X POST 'http://localhost:8080/v1/api/messages' \
  -H 'Content-Type: application/json' \
  -d '{"message":"I would like a demo for 100 users.","senderEmail":"alice@example.com"}'

curl -u user:user-dev-password 'http://localhost:8080/v1/api/messages?page=0&size=10'
curl -u admin:admin-dev-password 'http://localhost:8080/v1/api/leads?page=0&size=10'
```

`message` is required, nonblank, and at most 2,000 characters; `senderEmail` is optional and must be a valid email if supplied. A successful POST returns `201` with `message`, `analysis`, and `leadId`. If the AI qualifies the message as a lead, `leadId` is non-null and the response includes a `Location` header. Otherwise `leadId` is null and there is no `Location` header. AI results are not deterministic.

Interactive OpenAPI docs for `/leads` and `/messages` are at `http://localhost:8080/v1/api/swagger-ui.html` in the `dev` profile. They are disabled in `prod`.

Use a real `leadId` from a successful POST or an `id` from the leads list:

```sh
LEAD_ID=42 # Replace with an ID from your response
curl -u admin:admin-dev-password "http://localhost:8080/v1/api/leads/$LEAD_ID"
```

Both list endpoints use zero-based `page` and `size` parameters; they default to 20 items sorted by `createdAt` descending, and the maximum page size is 25. Responses include `content` and `page` metadata. You can override sorting with, for example, `sort=createdAt,asc`.

## Web UI

A server-rendered interface (Thymeleaf and Bootstrap 5, loaded from a CDN) sits next to the API. Open these pages in a browser:

| Page | URL |
| --- | --- |
| Log in | `http://localhost:8080/v1/api/login` |
| Send a message | `http://localhost:8080/v1/api/ui/messages/new` |
| Stored messages | `http://localhost:8080/v1/api/ui/messages` |
| Edit a message | `http://localhost:8080/v1/api/ui/messages/{id}/edit` |
| Leads | `http://localhost:8080/v1/api/ui/leads` |
| Lead detail | `http://localhost:8080/v1/api/ui/leads/{id}` |
| Edit a lead | `http://localhost:8080/v1/api/ui/leads/{id}/edit` |
| Manage users (admin, demo) | `http://localhost:8080/v1/api/ui/admin/users` |
| Change own password (admin, user) | `http://localhost:8080/v1/api/ui/account/password` |

`http://localhost:8080/v1/api/ui` is the home page.

On the list pages, click a column header to sort by it; click again to reverse the order. The sort is kept when you change page. `priority` sorts alphabetically (HIGH, LOW, MEDIUM), not by severity.

The leads list can be filtered by search text (`searchString`, trimmed and capped at 100 characters), lead type, priority, category, and a created-from and created-to date. Filters are kept when you sort or change page.

To edit a lead, open it and choose edit. You can change the title (required, up to 255 characters), lead type, priority, category (must fit the lead type, otherwise it is left empty) and summary (required, up to 1,000 characters). The id, creation date and source message cannot be changed. To delete leads, select them in the list and submit; you return to the first page with your filters, sort and page size kept. Editing and deleting leads is available only in the web UI, not in the REST API. Messages can be edited from the message list or with `PUT /messages/{id}`.

Reading and creating data use the same services as the API, so they follow the same rules. A message that the AI cannot analyse is still saved; the list page then shows a warning. Templates are in `src/main/resources/templates`.

## How it works and errors

`LeadIntakeService` saves each message before requesting AI qualification. It creates a lead ticket only when the analysis identifies a lead; the saved message remains even if qualification fails. In the `dev` profile, data is stored in in-memory H2 databases and is lost on restart.

## Security

### HTTPS

In `prod`, run the app behind a proxy that terminates HTTPS and sends `X-Forwarded-For` and `X-Forwarded-Proto`. Do not expose port 8080 to the internet directly. The proxy must have a private network address, or be listed in `server.tomcat.remoteip.internal-proxies`; otherwise all visitors appear to share the proxy's address, and with it the login limit. The session cookie is marked `secure`; set `SESSION_COOKIE_SECURE=false` to try `prod` over plain HTTP from another machine.

### Limits

- **Failed logins:** after 10 from one address within 15 minutes, further attempts from it get `429` (the web form shows a message) until the 15 minutes end.
- **Demo AI requests:** all `DEMO` accounts share 50 a day (`APP_DEMO_AI_DAILY_LIMIT`). After that, `POST /messages` answers `429`; a submitted message is still saved, without a lead.

Both counts are kept in memory, per instance, and reset on restart.

### Passwords, logging and browser protection

Administrators and users change their own password with **Change password** in the navigation bar; their other sessions end. The demo account cannot. Failed logins, web logins and account changes (with who made them) are logged.

Pages send a Content-Security-Policy that allows scripts only from the application, so put scripts and styles in `src/main/resources/static`, not inline. The Bootstrap stylesheet has an integrity hash; update it together with the version.

## Profiles

- **`dev`** (default): two embedded H2 in-memory databases (primary and demo), built by Flyway on each start, H2 console enabled, DEBUG logging for the application, Hibernate SQL and RestClient calls. Logs go to the console and to `logs/smartlead-dev.log` (rolling, 7 days).
- **`prod`**: PostgreSQL 18, schema managed by Flyway (`src/main/resources/db/migration`) with Hibernate `ddl-auto=validate`, no H2 console, no SQL logging, INFO logging to the console only. Exception details are not returned to HTTP clients.
- Select a profile with the `SPRING_PROFILES_ACTIVE` environment variable (e.g. `SPRING_PROFILES_ACTIVE=prod`).

H2 console (dev): `http://localhost:8080/v1/api/h2-console`, JDBC URL `jdbc:h2:mem:smartlead`, user `sa`, empty password.

### Running prod locally

1. Add the settings to your git-ignored `.env` (see `.env-dummy`): `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DEMO_DB_URL`, `DEMO_DB_USERNAME`, `DEMO_DB_PASSWORD`, `APP_ADMIN_USERNAME`, `APP_ADMIN_PASSWORD`, and optionally `APP_DEMO_PASSWORD` for the demo account. Docker Compose reads the same `DB_USERNAME` and `DB_PASSWORD`.
2. Start PostgreSQL 18: `docker compose up -d`. A new volume gets both `smartlead` and `smartlead_demo`. If your volume already exists, create the demo database once: `docker compose up -d && docker compose exec postgres sh -c 'createdb -U "$POSTGRES_USER" smartlead_demo'`.
3. Run the app: `SPRING_PROFILES_ACTIVE=prod mvn spring-boot:run`.

`DEMO_DB_*` and `APP_DEMO_*` are different things. `DEMO_DB_URL`, `DEMO_DB_USERNAME` and `DEMO_DB_PASSWORD` are how the app connects to the demo **database**, so they hold a PostgreSQL user (with Docker Compose, the same values as `DB_USERNAME` and `DB_PASSWORD`). `APP_DEMO_USERNAME` and `APP_DEMO_PASSWORD` are the **login** for people trying the app.

The app fails at startup if a `DB_*` or `DEMO_DB_*` connection setting is missing, or if `DEMO_DB_URL` equals `DB_URL`. Unlike dev, prod data persists across restarts.

Schema changes go in a new Flyway migration (`V4__...sql`, and so on); it is applied to both databases. The fake demo data is in `src/main/resources/db/demo`: 100 messages generated with Ollama and then hand-checked, 25 each of high, medium and low priority leads and 25 that are not leads. It is only loaded into a database with no messages. To reset the demo database, drop and recreate it, then restart. Never edit an applied migration.

### Database users

Use two PostgreSQL roles in production:

- **Migration user** (`DB_MIGRATION_USERNAME`, `DB_MIGRATION_PASSWORD`): owns the schema and runs Flyway. Needs DDL rights.
- **Application user** (`DB_USERNAME`, `DB_PASSWORD`): reads and writes data only.

If `DB_MIGRATION_*` is not set, the application user runs migrations, which is fine for local work but not for production. Example application role (run as the migration user, after the schema exists):

```sql
CREATE ROLE smartlead_app LOGIN PASSWORD '...';
GRANT CONNECT ON DATABASE smartlead TO smartlead_app;
GRANT USAGE ON SCHEMA public TO smartlead_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON comment, ticket, app_user TO smartlead_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO smartlead_app;
```

Give the demo database its own role, with the same grants inside `smartlead_demo` and no access to production, so a configuration mistake cannot point demo accounts at real data:

```sql
REVOKE CONNECT ON DATABASE smartlead FROM PUBLIC;
CREATE ROLE smartlead_demo_app LOGIN PASSWORD '...';
GRANT CONNECT ON DATABASE smartlead_demo TO smartlead_demo_app;
```

### Running migrations across several instances

Flyway locks the schema, so instances may start together. A failed migration, though, stops every instance that tries it. For more than one instance, run one instance (or a deploy step) with migrations on, then start the rest with `DB_MIGRATE_ON_STARTUP=false`.

### Verifying a hand-made schema

Hibernate's `validate` checks table, column and type only. It does not check `CHECK` or `UNIQUE` constraints, lengths or indexes. Before a database created by hand is baselined, run this and compare it with a database created by the migrations. Expected: 3 `CHECK` constraints and 1 `UNIQUE` on `ticket`, and both `created_at` indexes.

```sql
SELECT conrelid::regclass AS table_name, contype, COUNT(*)
FROM pg_constraint
WHERE conrelid IN ('comment'::regclass, 'ticket'::regclass) AND contype IN ('c', 'u', 'p', 'f')
GROUP BY 1, 2 ORDER BY 1, 2;

SELECT tablename, indexname FROM pg_indexes
WHERE tablename IN ('comment', 'ticket') ORDER BY 1, 2;
```

### Backups and rollback

Before any deploy that runs a migration, take a backup:

```sh
pg_dump --format=custom --file=smartlead-before-deploy.dump smartlead
```

Flyway Community has no undo. To roll back a migration by hand, run its reverse script from `docs/db/rollback/` (for example `V2__rollback.sql`), then delete its row so Flyway treats it as not applied:

```sql
DELETE FROM flyway_schema_history WHERE version = '2';
```

`V3__rollback.sql` removes all accounts and the record of who sent each message. The current application needs both, so only run it when going back to a version without logins.

If the rollback is more than dropping objects, restore from the backup instead.

**What prod logs:** request ids, lead ids, account ids, providers used, durations, and error types. For logins and account changes it also logs usernames and, for logins, client addresses; a username that does not exist is logged as `<unknown>`. These are personal data, so set your log retention accordingly. **What it does not log:** passwords, SQL or bind values, sender email addresses (dev shows them masked), message text, AI output, API keys, or Authorization headers. Error details appear at DEBUG only.

The AI service tries Groq, Hugging Face, then Ollama on provider failure. `GlobalExceptionHandler` returns problem details for common failures: `400` for invalid input or malformed JSON, `401` for missing or wrong credentials, `403` when the role does not allow the request, `404` for a missing lead or message (also one you may not see), `429` after too many failed logins or when the demo's daily AI requests are used up, `503` when all AI providers are unavailable, and `502` when qualification receives unparseable AI output. Unsupported methods return `405`, and unexpected errors return `500`.