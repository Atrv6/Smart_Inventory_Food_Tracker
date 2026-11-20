# SmartPantry migration report

**From:** Node 18 · Express 4 · MongoDB/Mongoose 9 · React 19 (JS, plain CSS)
**To:** Java 21 · Spring Boot 4.1 · PostgreSQL 18 (Flyway) · React 19 + TypeScript · Tailwind v4 · TanStack Query

The legacy codebase is not part of this repository; this report records what it contained and how it behaved under test.

---

## 1. What the legacy app had

| Area | What it did |
|---|---|
| Auth | Register/login with bcrypt + 7-day JWT stored in `localStorage`; `/me` |
| Families | Create a family (gets an 8-char join code), join by code, switch active family, leave, remove member, delete. Roles owner/admin/member, `allowMembersToDelete` setting |
| Pantry | Items shared per family: name, quantity + 14 units, 10 categories, 4 locations, expiry date, notes, stored `status` (fresh/expiring/expired). Search, filters, sort, batch delete/status. Optional Groq LLM call on create to pick category/location/advice |
| Shopping | Add, toggle purchased, "move to pantry" (+7 days expiry), delete |
| Waste | Manual log + an automatic log on **every** pantry delete; timeline/analytics with unit normalisation and 3 charts |
| Calories | Per-user daily doc of meals made from pantry items (LLM or heuristic estimates with a lot of sanity-check code), water, notes, history, stats |
| Recipes | 3 LLM suggestions from pantry items (static fallback), 1-hour in-memory cache |
| Dashboard | Counts, family members, recent items, admin totals |
| Notifications | Popup listing expiring/expired items on login |
| Dead code | Nodemailer email utility (never imported), `AcceptInvitation` page (calls a non-existent endpoint), `Recipe` model (never written), admin role (no way to become admin), `seed-all-data.js`/`add-waste-test-data.js` scripts |

## 2. What was tested and what was broken

I ran the legacy server against a scratch MongoDB and drove its API with a 61-check script, then linted and built the client.
**Result: 42/61 passed, 19 failed.** Client lint: 20 errors, 4 warnings. Client build: one 706 KB bundle.

### Security
| # | Problem | Evidence |
|---|---|---|
| S1 | `GET /api/test/users` is **unauthenticated** and lists every user | returned 200 with all users |
| S2 | `GET /api/debug/products` is unauthenticated and leaks other families' items | 200 |
| S3 | `POST /api/seed` is unauthenticated, so anyone can create accounts | 200 |
| S4 | CORS allows any origin *containing* `localhost` or `vercel.app` **with credentials** | `https://evil-localhost.attacker.com` and `https://phish.vercel.app` both allowed |
| S5 | Mass assignment: `PUT /products/:id` spreads `req.body`, so a member can move an item into **another family** by sending `familyId` | the item appeared in the attacker's family |
| S6 | Hard-coded JWT fallback secret `your_jwt_secret_key_here` if `JWT_SECRET` is unset, so tokens can be forged | code review |
| S7 | `.env.example` ships a broken multi-line, JWT-shaped "secret" | code review |
| S8 | Search input fed straight into a Mongo `$regex` (ReDoS / regex injection) | code review |

### Correctness
| # | Problem | Evidence |
|---|---|---|
| B1 | **New users are stuck**: every inventory/shopping/waste endpoint returns 400 "must be part of a family" until they create or join one, yet login redirects them straight to `/products` | 400 |
| B2 | Expiry `status` is stored and only recomputed on `save()`, so items stay "fresh" after expiring, and editing the date via `findByIdAndUpdate` doesn't update it either | an item whose expiry was set to yesterday stayed `fresh` |
| B3 | Batch status endpoint can mark an expired item "fresh" | confirmed |
| B4 | With AI enabled (the default) the user's chosen category/location are **overwritten**, even with no API key (fallback = other/pantry) | chose dairy/fridge → got other/pantry |
| B5 | Shopping → pantry crashes on free-text categories (e.g. "Dairy & Eggs") **after** already toggling the item purchased | 400, item left purchased |
| B6 | Dashboard "Shopping items" is always 0 (queries `userId`, which shopping items never set) | 0 |
| B7 | Calorie `/stats` always returns zeros (string userId not cast in the aggregate) | all zeros |
| B8 | The seeded demo user can't log in: password hashed twice (manual bcrypt + pre-save hook) | 400 invalid credentials |
| B9 | Deleting a family leaves its items, shopping and waste orphaned | 4 / 2 / 2 orphaned docs |
| B10 | Every pantry delete is logged as waste (reason "other"), so analytics count eaten food and typos | code review |
| B11 | Validation errors come back as 500 (short password, valid `.travel` email rejected by a 2–3 letter TLD regex) | 500 |
| B12 | Server-local timezone date maths (`setHours`, UTC `toISOString`) means off-by-one days for users in other zones | code review |
| B13 | Owner is told to "assign ownership to another member" but no endpoint exists for that | code review |
| B14 | README documents endpoints that don't exist (`/api/items`, `/api/categories`); products live at `/products`, not under `/api` | code review |
| B15 | Landing page shows invented stats ("1000+ users, 50K items, 25% waste reduction") | code review |

## 3. What the new system does

### Architecture
- **Backend:** Spring Boot 4.1, organised by feature (`auth`, `household`, `pantry`, `shopping`, `waste`, `nutrition`, `recipe`, `ai`, `dashboard`).
  JPA + Flyway-managed PostgreSQL schema with real foreign keys and `ON DELETE CASCADE`, UUID ids, `DATE` columns for
  expiry/diary days, optimistic locking on pantry items. Stateless JWT via Spring Security's OAuth2 resource server (HS256),
  BCrypt-12. Bean Validation on explicit request DTOs (records). RFC 7807 errors with per-field messages.
- **Frontend:** TypeScript, Tailwind v4 design system (light/dark/auto), TanStack Query cache with targeted
  invalidation and optimistic updates, route-level code splitting, toasts, accessible dialogs, responsive down to 360 px.

### Fixes, mapped to the problems above
| Problem | Fix |
|---|---|
| S1–S3 | Debug/test/seed endpoints removed. Demo data is a startup seeder behind `DEMO_DATA=true` |
| S4 | CORS allows an exact origin list only, and dev uses the Vite proxy so no CORS is needed |
| S5 | Request DTOs whitelist writable fields. Every lookup is `WHERE id = ? AND household_id = <caller's>`, and other households' ids return 404 |
| S6–S7 | No fallback secret: an unset `JWT_SECRET` produces a random per-start key, and one under 32 chars refuses to start |
| S8 | Plain case-insensitive substring search, no regex |
| B1 | Every user gets a personal household at sign-up, and the service keeps the invariant "always has an active household" when someone leaves, is removed, or a household is deleted |
| B2–B3 | Status is **computed on every read** from the date and the user's warning window (configurable 1–30 days); there is nothing stored to go stale |
| B4 | "Smart fill" suggests category/location/expiry as you type and never overwrites a field you set yourself |
| B5 | One shared category enum, and checkout infers storage location and a realistic expiry per food (eggs 28 d, rice 365 d…) |
| B6–B7 | Correct counts, covered by tests |
| B8 | Demo user created once with one hash, covered by E2E login |
| B9 | DB cascades plus member reassignment, covered by a test |
| B10 | Three explicit actions: **Use** (consumed), **Toss** (waste with reason/value), **Delete** (mistake, not logged) |
| B11 | 400 with field errors; standard email validation |
| B12 | Client sends `X-Time-Zone`; dates are plain dates computed in the user's zone |
| B13 | Transfer ownership, promote/demote admins, regenerate invite code |
| B14 | README rewritten with the real API |
| B15 | Replaced with real feature copy |

### New or improved features
- **Offline food knowledge base** (about 60 foods with aliases): category, storage spot, shelf life, storage tip, nutrition per 100 g. The app is fully useful with no AI key; the LLM is optional and its answers are sanity-checked against it.
- **Expiry alerts bell** in the header (replaces the login popup), deep-linking to filtered pantry views.
- **Pantry:** URL-synced filters, low-stock thresholds, partial "use", bulk use/toss/delete, quick expiry presets, who added and who changed each item.
- **Shopping:** grouped by category, priorities, suggestions from low-stock/expiring pantry items, optimistic ticking, "put away" checkout.
- **Recipes:** ideas built around soon-to-expire items (AI or offline templates), save and favourite.
- **Nutrition:** log several pantry items as one meal (all-or-nothing) or free-form foods with manual calories; undo with "return to pantry"; macro split, water glasses, notes, 7/30-day history with a goal line; personal calorie/water goals.
- **Waste insights:** 7/30/90-day periods, comparison with the previous period, by category, by reason, most-wasted items with a tip, kg/L/pieces totals, editable log.
- **Settings:** profile, goals, expiry warning window, password change, theme, currency.

### Removed
Admin role and global admin stats (there was no way to become admin), email invitations (never wired up),
unauthenticated debug/seed endpoints, fake landing-page stats, the Vercel/Railway deployment configs (deployment was out of scope).

## 4. Verification of the new system

| Check | Result |
|---|---|
| Backend integration tests (MockMvc + Testcontainers Postgres) | **32/32 pass**. Includes a regression test for each legacy bug above |
| Frontend unit tests (Vitest) | 8/8 pass |
| TypeScript `tsc -b` / oxlint | 0 errors / 0 warnings |
| Production build | passes; main chunk 124 KB, charts lazy-loaded |
| Browser E2E (Playwright + Chrome, scripted) | **19/19 steps pass**: register, smart fill, filters, use/toss, shopping checkout, recipes, nutrition, household, auth redirects, demo tour, dark mode, 390 px mobile with no horizontal overflow. No console errors other than the intentional 400/401 checks |

Bugs found and fixed during this testing: a household detail NPE right after create/join, and login not returning to the originally requested page.

## 5. Known limitations / next steps
- Not hardened for deployment (by request): no rate limiting on login, JWT kept in `localStorage`, no refresh tokens, no email verification or password reset.
- No real-time sync between household members (data refreshes on focus and after each action).
- Data isn't migrated from MongoDB. The schemas differ substantially; a one-off import script is possible if there is real data worth keeping.
- The knowledge-base nutrition numbers are typical approximations, not label data.
