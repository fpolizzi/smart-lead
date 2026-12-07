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

The API listens at `http://localhost:8080/v1/api`.

## API

| Method | Route | Description |
| --- | --- | --- |
| GET | `/ai` | Generate text from the required `userInput` query parameter. |
| POST | `/messages` | Store and qualify a message; optionally create a lead. |
| GET | `/messages` | List stored messages. |
| GET | `/leads` | List qualified leads. |
| GET | `/leads/{leadId}` | Retrieve a lead by numeric ID. |

Examples (run with the application running):

```sh
curl -G 'http://localhost:8080/v1/api/ai' --data-urlencode 'userInput=Hello'

curl -i -X POST 'http://localhost:8080/v1/api/messages' \
  -H 'Content-Type: application/json' \
  -d '{"message":"I would like a demo for 100 users.","senderEmail":"alice@example.com"}'

curl 'http://localhost:8080/v1/api/messages?page=0&size=10'
curl 'http://localhost:8080/v1/api/leads?page=0&size=10'
```

`message` is required, nonblank, and at most 2,000 characters; `senderEmail` is optional and must be a valid email if supplied. A successful POST returns `201` with `message`, `analysis`, and `leadId`. If the AI qualifies the message as a lead, `leadId` is non-null and the response includes a `Location` header. Otherwise `leadId` is null and there is no `Location` header. AI results are not deterministic.

Interactive OpenAPI docs for `/ai`, `/leads` and `/messages` are at `http://localhost:8080/v1/api/swagger-ui.html` in the `dev` profile. They are disabled in `prod`.

Use a real `leadId` from a successful POST or an `id` from the leads list:

```sh
LEAD_ID=42 # Replace with an ID from your response
curl "http://localhost:8080/v1/api/leads/$LEAD_ID"
```

Both list endpoints use zero-based `page` and `size` parameters; they default to 20 items sorted by `createdAt` descending, and the maximum page size is 25. Responses include `content` and `page` metadata. You can override sorting with, for example, `sort=createdAt,asc`.

## Web UI

A server-rendered interface (Thymeleaf and Bootstrap 5, loaded from a CDN) sits next to the API. Open these pages in a browser:

| Page | URL |
| --- | --- |
| Send a message | `http://localhost:8080/v1/api/ui/messages/new` |
| Stored messages | `http://localhost:8080/v1/api/ui/messages` |
| Leads | `http://localhost:8080/v1/api/ui/leads` |
| Lead detail | `http://localhost:8080/v1/api/ui/leads/{id}` |
| Edit a lead | `http://localhost:8080/v1/api/ui/leads/{id}/edit` |

`http://localhost:8080/v1/api/ui` is the home page.

On the list pages, click a column header to sort by it; click again to reverse the order. The sort is kept when you change page. `priority` sorts alphabetically (HIGH, LOW, MEDIUM), not by severity.

The leads list can be filtered by search text (`searchString`, trimmed and capped at 100 characters), lead type, priority, category, and a created-from and created-to date. Filters are kept when you sort or change page.

To edit a lead, open it and choose edit. You can change the title (required, up to 255 characters), lead type, priority, category (used only for `SUPPORT` leads) and summary (required, up to 1,000 characters). The id, creation date and source message cannot be changed. To delete leads, select them in the list and submit; you return to the first page with your filters, sort and page size kept. Editing and deleting are available only in the web UI, not in the REST API.

Reading and creating data use the same services as the API, so they follow the same rules. A message that the AI cannot analyse is still saved; the list page then shows a warning. Templates are in `src/main/resources/templates`.

## How it works and errors

`LeadIntakeService` saves each message before requesting AI qualification. It creates a lead ticket only when the analysis identifies a lead; the saved message remains even if qualification fails. In the `dev` profile, data is stored in an in-memory H2 database and is lost on restart.

## Profiles

- **`dev`** (default): embedded H2 in-memory database, schema recreated on each start, H2 console enabled, DEBUG logging for the application, Hibernate SQL and RestClient calls. Logs go to the console and to `logs/smartlead-dev.log` (rolling, 7 days).
- **`prod`**: PostgreSQL 18, schema managed by Flyway (`src/main/resources/db/migration`) with Hibernate `ddl-auto=validate`, no H2 console, no SQL logging, INFO logging to the console only. Exception details are not returned to HTTP clients.
- Select a profile with the `SPRING_PROFILES_ACTIVE` environment variable (e.g. `SPRING_PROFILES_ACTIVE=prod`).

H2 console (dev): `http://localhost:8080/v1/api/h2-console`, JDBC URL `jdbc:h2:mem:smartlead`, user `sa`, empty password.

### Running prod locally

1. Add the database settings to your git-ignored `.env` (see `.env-dummy`): `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`. Docker Compose reads the same `DB_USERNAME` and `DB_PASSWORD`.
2. Start PostgreSQL 18: `docker compose up -d`.
3. Run the app: `SPRING_PROFILES_ACTIVE=prod mvn spring-boot:run`.

The app fails at startup if `DB_URL`, `DB_USERNAME` or `DB_PASSWORD` is missing. Unlike dev, prod data persists across restarts.

Schema changes go in a new Flyway migration (`V3__...sql`, and so on). Never edit an applied migration.

### Database users

Use two PostgreSQL roles in production:

- **Migration user** (`DB_MIGRATION_USERNAME`, `DB_MIGRATION_PASSWORD`): owns the schema and runs Flyway. Needs DDL rights.
- **Application user** (`DB_USERNAME`, `DB_PASSWORD`): reads and writes data only.

If `DB_MIGRATION_*` is not set, the application user runs migrations, which is fine for local work but not for production. Example application role (run as the migration user, after the schema exists):

```sql
CREATE ROLE smartlead_app LOGIN PASSWORD '...';
GRANT CONNECT ON DATABASE smartlead TO smartlead_app;
GRANT USAGE ON SCHEMA public TO smartlead_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON comment, ticket TO smartlead_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO smartlead_app;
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

If the rollback is more than dropping objects, restore from the backup instead.

**What prod logs:** request ids, lead ids, providers used, durations, and error types. **What it does not log:** SQL or bind values, sender email addresses (dev shows them masked), message text, AI output, API keys, or Authorization headers. Error details appear at DEBUG only.

The AI service tries Groq, Hugging Face, then Ollama on provider failure. `GlobalExceptionHandler` returns problem details for common failures: `400` for invalid input or malformed JSON, `404` for a missing lead, `503` when all AI providers are unavailable, and `502` when qualification receives unparseable AI output. Unsupported methods return `405`, and unexpected errors return `500`.