# SplitWise Pro

Share expenses with a group, see who owes whom, and record payments.

**Stack:** Next.js + TypeScript, Spring Boot (Java 25), PostgreSQL, Redis, Spring Security with JWT.

## Run it

You need Docker, Java 25 and Node 22. Use three terminals, each starting in this folder.

1. Databases and test mailbox: `docker compose up -d --wait`
2. API on port 8080: `cd backend`, then `.\mvnw.cmd spring-boot:run` (macOS/Linux: `./mvnw spring-boot:run`)
3. Website on port 3000: `cd frontend`, then `npm install` and `npm run dev`

Open <http://localhost:3000>. The database schema is created on first start.

For a filled-in app, run `node scripts/seed-demo.mjs` once while everything is running. The demo accounts are listed in
that script. `docker compose down -v` erases all local data.

To try groups on your own, register a second user in a private window and invite them by email.

## Invite emails

Out of the box, emails are caught by a local test mailbox instead of being delivered. Read them at
<http://localhost:8025>.

To send real emails, copy `.env.example` to `.env`, fill in your mail account and restart the API. For Gmail you need an
[app password](https://myaccount.google.com/apppasswords). `.env` is ignored by git; never commit it.

The link in an email points to `APP_URL`. While that is `localhost`, it only opens on your own computer.

## Tests

Docker must be running: the API tests start their own PostgreSQL and Redis containers.

- API: `cd backend`, then `.\mvnw.cmd test`
- Website: `cd frontend`, then `npm run lint` and `npm run build`

## How it works

| Part | Where |
|---|---|
| Sign-up, login, tokens | `backend/.../auth` |
| Groups, members, invites | `backend/.../group` |
| Expenses and split calculation | `backend/.../expense` |
| Net balances and debt simplification | `backend/.../balance` |
| Payments and reminders | `backend/.../settlement` |
| Notifications | `backend/.../notification` |
| Monthly spending reports | `backend/.../analytics` |
| Database schema | `backend/src/main/resources/db/migration` |
| Pages | `frontend/src/app` |

- **Balances are never stored.** They are calculated from expenses and payments each time, so they can't drift.
- **Splits are exact to the cent.** 100.00 between three people is 33.34 + 33.33 + 33.33.
- **Debts are simplified.** If A owes B and B owes C, A pays C. A group of n people never needs more than n − 1 payments.
- **Login** uses a 15-minute JWT held in memory plus a 14-day refresh token in an httpOnly cookie. Refresh tokens live in
  Redis, so signing out ends the session.
- **Redis** also limits failed logins (10 per 15 minutes), reminders (one per person per day) and invite emails (20 per hour), and caches spending
  reports until an expense changes.
- **Members can only leave with a settled balance**, and expenses that include a former member can't be changed.

## Settings

Set these as environment variables, or in `.env`. The defaults are for local development only.

| Variable | Used by | Default |
|---|---|---|
| `JWT_SECRET` | API | Random on each start. **Set it in production**, at least 32 characters |
| `COOKIE_SECURE` | API | `false`. **Set to `true` when served over HTTPS** |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | API | Local database, `splitwise` / `splitwise` |
| `REDIS_HOST`, `REDIS_PORT` | API | `localhost`, `6379` |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | API | Local test mailbox |
| `MAIL_STARTTLS` | API | `false`. Set to `true` for a real mail server |
| `MAIL_FROM` | API | Same as `MAIL_USERNAME` |
| `APP_URL` | API, links in emails | `http://localhost:3000` |
| `REMINDER_CRON` | API | `0 0 9 * * MON` (Mondays at 9:00) |
| `BACKEND_URL` | Website, at build time | `http://localhost:8080` |

## Not included

- Only invites are emailed. Other notifications appear inside the app.
- Email addresses aren't verified, so someone could register with an address that isn't theirs and see its invites. Add
  verification before opening sign-up to the public.
- No password reset.
- Payments are only recorded. The app never moves money.
