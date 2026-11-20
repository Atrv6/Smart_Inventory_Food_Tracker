# SmartPantry

Track what's in your kitchen, use it before it expires, and waste less.
A rewrite of the original Node/Express/MongoDB app on **Spring Boot 4 · React 19 · PostgreSQL 18**.

See [`docs/MIGRATION_REPORT.md`](docs/MIGRATION_REPORT.md) for what the legacy app had, what was broken, and what changed.

## Run it locally

Prerequisites: Java 21+, Node 20+, Docker (for Postgres).

```bash
# 1. Database
docker compose up -d

# 2. API on :8080 (DEMO_DATA seeds demo@smartpantry.dev / demo1234)
cd backend
JWT_SECRET=change-me-to-a-long-random-string-32chars DEMO_DATA=true ./mvnw spring-boot:run

# 3. Web app on :5173 (proxies /api to :8080)
cd frontend
npm install
npm run dev
```

Open http://localhost:5173 and sign in as **demo@smartpantry.dev / demo1234**, or create an account.

No Docker? Run `./mvnw spring-boot:test-run` in `backend/` instead of steps 1–2. It starts a throwaway
Postgres via Testcontainers (it still needs a container runtime), or point `DATABASE_URL` at any Postgres 15+.

## Configuration (backend environment variables)

| Variable | Default | Purpose |
|---|---|---|
| `DATABASE_URL` | `jdbc:postgresql://localhost:5432/smartpantry` | JDBC URL |
| `DATABASE_USER` / `DATABASE_PASSWORD` | `smartpantry` / `smartpantry` | DB credentials |
| `JWT_SECRET` | *(random per start)* | HMAC key, min 32 chars. If unset, sessions reset on every restart |
| `JWT_TTL` | `7d` | Session length |
| `CORS_ORIGINS` | `http://localhost:5173` | Comma-separated exact origins (only needed when not using the Vite proxy) |
| `GROQ_API_KEY` | *(empty)* | Optional. Enables LLM smart fill, nutrition estimates and recipes |
| `AI_BASE_URL` / `AI_MODEL` | Groq / `llama-3.1-8b-instant` | Any OpenAI-compatible endpoint |
| `DEMO_DATA` | `false` | Seed the demo account on startup |
| `PORT` | `8080` | HTTP port |

Frontend: `VITE_API_URL` (optional) points the built app at an API on another origin. In dev, leave it unset and use the proxy.

Without an AI key, everything still works. A built-in food knowledge base (about 60 foods) provides category,
storage location, shelf life, nutrition per 100 g and recipe templates.

## Tests

```bash
cd backend && ./mvnw test        # 32 tests: JUnit + MockMvc against real Postgres (Testcontainers)
cd frontend && npm test          # Vitest unit tests
cd frontend && npm run lint && npm run typecheck && npm run build
```

## Project layout

```
backend/                Spring Boot API (package-by-feature)
  src/main/java/com/smartpantry/
    auth/ user/         JWT auth, profile, password
    household/          households, members, roles, invite codes
    pantry/             inventory, computed expiry status, consume/discard/bulk
    shopping/           shopping list, suggestions, checkout → pantry
    waste/              waste log + analytics
    nutrition/          food diary, water, history
    recipe/             suggestions (AI or templates), saved recipes
    ai/                 optional LLM client + offline FoodKnowledge
    dashboard/ demo/ common/ config/
  src/main/resources/db/migration/   Flyway SQL migrations
frontend/               React + TypeScript + Vite + Tailwind v4 + TanStack Query
  src/pages/            one file per screen (code-split)
  src/components/       UI kit, app shell, pantry dialogs
  src/lib/              API client, query hooks, types, formatting
docker-compose.yml      Postgres for local dev
```

## API overview

All endpoints are under `/api`, take and return JSON, and need `Authorization: Bearer <token>` except register and login.
The client sends `X-Time-Zone` (IANA name) so "today" means the user's today. Errors use RFC 7807 problem
documents: `{ status, title, detail, errors?: { field: message } }`.

| Area | Endpoints |
|---|---|
| Auth | `POST /auth/register`, `POST /auth/login`, `GET/PATCH /me`, `POST /me/password` |
| Households | `GET /households`, `GET /households/active`, `GET/PATCH/DELETE /households/{id}`, `POST /households`, `POST /households/join`, `POST /households/{id}/activate`, `/invite-code`, `/leave`, `/transfer-ownership`, `PATCH/DELETE /households/{id}/members/{userId}` |
| Pantry | `GET/POST /pantry`, `GET/PUT/DELETE /pantry/{id}`, `POST /pantry/{id}/consume`, `/discard`, `/add-to-shopping`, `POST /pantry/bulk`, `GET /pantry/summary`, `GET /pantry/alerts` |
| Shopping | `GET/POST /shopping`, `PUT/DELETE /shopping/{id}`, `POST/DELETE /shopping/{id}/purchased`, `DELETE /shopping/purchased`, `POST /shopping/checkout`, `GET /shopping/suggestions` |
| Waste | `GET/POST /waste`, `DELETE /waste/{id}`, `GET /waste/analytics?days=` |
| Nutrition | `GET/PUT /nutrition/day`, `POST /nutrition/entries`, `POST /nutrition/meals`, `DELETE /nutrition/entries/{id}?restore=`, `GET /nutrition/history?days=` |
| Recipes | `GET /recipes/suggestions?refresh=`, `GET/POST /recipes/saved`, `PUT/DELETE /recipes/saved/{id}/favorite`, `DELETE /recipes/saved/{id}` |
| AI | `GET /ai/status`, `POST /ai/classify`, `GET /ai/nutrition` |
| Other | `GET /dashboard`, `GET /actuator/health` |
