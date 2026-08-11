# Savvio — backend

Spring Boot API behind [Savvio](https://github.com/igorgardzielewski/savvio), a personal finance app whose AI assistant answers with rendered UI blocks instead of plain text. This service owns the data, the AI orchestration and everything the mobile client is not allowed to decide for itself.

Built solo as an engineering thesis project at Lodz University of Technology.

---

## What lives here

**Generative UI orchestration.** The chat endpoint gathers the user's transactions, budgets and subscriptions, hands them to Gemini together with a JSON schema, and returns a list of typed blocks the app renders. The schema constrains `type` to an enum of exactly the blocks the client knows, so the model cannot invent a component that does not exist.

Two rules shape the contract:

- **The model computes chart values.** Sums and aggregations arrive ready to plot; the client never recalculates them.
- **Reference blocks carry database IDs only.** For transactions, budget categories and subscriptions the model returns `transactionIds: [101, 102]` and the app fetches the records itself — so the model has no opportunity to restate an amount incorrectly.

**Receipt analysis.** An uploaded photo is sent to the model under a strict schema covering shop, date and line items with unit, quantity, unit price and row total. The response carries its own `status` field, so an unreadable photo comes back as an explicit failure rather than plausible-looking invented numbers.

**Shared family budgets.** Members of a household work on one budget, with changes pushed to every connected device over STOMP/WebSocket.

**The rest.** JWT authentication with Google sign-in, Stripe subscriptions with webhook handling, push notifications through Firebase, period reports, savings goals, scheduled jobs for recurring charges, per-user rate limiting on AI calls, and Caffeine caching.

---

## Stack

Java · Spring Boot · PostgreSQL + JPA · Spring Security (JWT, OAuth2) · WebSocket (STOMP) · Google GenAI SDK (Gemini) · Stripe · Firebase Admin · Caffeine · springdoc-openapi · Gradle

---

## Layout

```
controller/   REST endpoints — auth, transactions, budgets, goals,
              subscriptions, family, reports, AI, Stripe, users
service/      business logic; GeminiService holds all prompt and schema work
repository/   Spring Data repositories
model/        JPA entities
dto/          request/response objects, dto/ai holds the block contract
security/     JWT filter, token provider, security configuration
config/       WebSocket, cache, CORS, OpenAPI
scheduler/    recurring jobs
```

---

## Running it

Requires JDK 17+, PostgreSQL, and — for e-mail in development — [Mailpit](https://mailpit.axllent.org/).

```bash
createdb savvio
cp .env.example .env      # fill in your own keys
set -a; source .env; set +a
./gradlew bootRun
```

Spring does not read `.env` on its own, hence the `source` line. If you would rather not export variables into your shell, put the same values in `src/main/resources/application-local.properties` (gitignored) and start with `--spring.profiles.active=local`.

`./start-dev.sh` checks Mailpit, PostgreSQL and port 8080 before you start.

Once running, the API documents itself at `http://localhost:8080/swagger-ui.html`.

**Configuration.** Every credential is read from the environment; `application.properties` contains no real values. The one exception is a throwaway `jwt.secret` default so the app boots on a fresh clone — replace it with `openssl rand -hex 32` output for anything beyond local development.

---

## Status

Feature-complete as a thesis project and defended. Not running in production, so treat the deployment side (secret management, migrations, observability) as unfinished rather than as an example to copy.

A feature that pulled purchase confirmations from a mailbox through the Gmail API was prototyped and removed: extraction quality on real messages was too unreliable for financial data, and there was not enough labelled data to fine-tune against. Photographing a receipt turned out to be both more accurate and closer to how people actually record spending.
