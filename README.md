# Tean project Semestral project

**[Open FinanceFlow](https://financeflow-vistula-73875.onrender.com/)**

Create a new account with a unique test username and password. If Render displays a loading screen, wait for the free instance to wake up. No local installation is required.

**FinanceFlow** is a personal budget tracker for individual accounts. Record income and expenses in PLN, review a month, compare spending with a limit and identify the largest expense categories.

[Local demo after startup](http://127.0.0.1:8080/) · [Repository](https://github.com/vistula-team-project-73875/Tean-project-Semestral-project) · [Test runs](https://github.com/vistula-team-project-73875/Tean-project-Semestral-project/actions) · [Pull requests](https://github.com/vistula-team-project-73875/Tean-project-Semestral-project/pulls?q=is%3Apr)

![Monthly dashboard with sample data](docs/dashboard.png)

[Sign-in screen](docs/login.png) · [Mobile layout](docs/mobile.png)

## Cloud deployment

The [Render Blueprint](render.yaml) defines a Docker web service. After both verification jobs pass, GitHub Actions sends the tested main commit to Render through the RENDER_DEPLOY_HOOK repository secret. Only pushes to main in the original repository can trigger publication. Check the Render dashboard for final deployment status. The [Docker image](Dockerfile) contains the frontend and backend. Use the Free instance and a dedicated free Neon PostgreSQL database. In Render, set the secret DATABASE_URL to the direct PostgreSQL connection URI from Neon. Never commit the URI or include it in screenshots. The cloud profile requires a database and verifies the remote TLS certificate. The local H2 file is separate and is never uploaded.

Use synthetic data only. On free hosting the first visit after inactivity can take about a minute. After a restart, sign in again to retrieve saved transactions. No shared demonstration password is required.

## Run locally

Use a JDK (21 recommended), Git and a browser. The Maven wrapper downloads Maven and dependencies on the first build. No external database, API keys or paid services are required.

~~~sh
git clone https://github.com/vistula-team-project-73875/Tean-project-Semestral-project.git
cd Tean-project-Semestral-project
./mvnw clean package
java -jar target/financeflow-1.0.0.jar
~~~

On Windows use `mvnw.cmd clean package` in Command Prompt. On macOS, `./Start.command` builds when needed and opens the browser. Visit http://127.0.0.1:8080/ and stop the server with Ctrl+C. This is a local demonstration. Use sample data and a unique test password. The server binds to loopback.

### Demonstration

1. Choose **Create an account**. Use 3–32 letters, digits or underscores and a password of at least eight characters.
2. Select a month and set a budget of 1,000 PLN. A zero budget turns off tracking.
3. Add 3,000 PLN of salary as income and a 250 PLN food expense. Check that the balance is 2,750 PLN and 750 PLN remains in the budget.
4. Filter by Food. The list narrows while the totals and chart reflect the whole month. Select an entry to edit or delete it.
5. Restart from the same directory and sign back in to verify persistence. A second account should have an empty ledger.

## Architecture

~~~mermaid
flowchart LR
  Browser[HTML, CSS and JavaScript] -->|JSON and session cookie| API[Spring Boot REST controller]
  API -->|Prepared statements| JDBC[JdbcTemplate]
  JDBC --> DB[(H2 locally or Neon PostgreSQL in cloud)]
~~~

Spring Boot serves the [web client](src/main/resources/static) and [REST API](src/main/java/finance/FinanceFlow.java) from one origin. The controller validates requests, hashes passwords with PBKDF2 and derives the account ID from the session. Every ledger query includes the owner ID. Sessions expire after 30 minutes of inactivity.

The [SQL schema](src/main/resources/schema.sql) creates three tables on startup. One account owns many entries and at most one budget per month. An index on owner and date supports monthly queries. Money is stored as DECIMAL(12,2). The browser sums integer grosze and draws the chart using CSS. Monthly balance is income minus expenses within the selected month, without carryover.

H2 stores records in `./data/financeflow.mv.db` relative to the launch directory. Keep this directory private. H2 is suited to a single local application instance. Concurrent servers should use separate databases.

## REST API

Send JSON with Content-Type application/json. Keep the session cookie returned by registration or login.

| Method | Path | Purpose |
| --- | --- | --- |
| POST | /api/register | Create an account and sign in (201) |
| POST | /api/login | Start a session |
| GET | /api/me | Current user |
| DELETE | /api/session | Sign out |
| GET | /api/transactions?month=2026-12 | Entries and budget for December |
| POST | /api/transactions | Create an entry (201) |
| PUT | /api/transactions/{id} | Replace a complete entry |
| DELETE | /api/transactions/{id} | Remove an entry |
| PUT | /api/budget?month=2026-12 | Set or replace a monthly limit |

Example with a fresh local test account in Bash:

~~~bash
api=http://127.0.0.1:8080/api
jar=$(mktemp)
curl -c "$jar" "$api/register" -H 'Content-Type: application/json' \
  -d '{"username":"example_user","password":"example-only-123"}'
curl -b "$jar" "$api/transactions" -H 'Content-Type: application/json' \
  -d '{"title":"Lunch","amount":27.50,"income":false,"category":"Food","booked":"2026-12-12"}'
curl -b "$jar" "$api/transactions?month=2026-12"
curl -b "$jar" -X DELETE "$api/session"
rm "$jar"
~~~

Validation errors return 400, invalid credentials or expired sessions 401, missing or inaccessible entries 404 and duplicate usernames 409.

## Verification

Run `./mvnw test` for [integration tests](src/test/java/finance/FinanceFlowTest.java) against an isolated in-memory database. CI also runs the same tests against a temporary PostgreSQL 17 service. [GitHub Actions](.github/workflows/check.yml) also runs a [Chromium test](ui/check.cjs) against the packaged server and captures screenshots using synthetic data.

## Team and contributions

| Student | Contribution status |
| --- | --- |
| Dmitrii Chkhartyshvili | Initial project setup and AI-assisted implementation through the course account. Responsible for reviewing the Java API and database tests. |
| Daniil Krylou | Proposed work: extend transaction filtering and verify the mobile layout. Contribution pending a separate pull request. |

The initial implementation was prepared with OpenAI Codex. Individual contributions should be verified against commits and pull requests before submission.
