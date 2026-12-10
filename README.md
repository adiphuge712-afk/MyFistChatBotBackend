# MyFistChatBotBackend

Spring Boot + Spring AI backend for a chatbot. It talks to any OpenAI-compatible model endpoint (configured with
`BASE_URL`; the model name is set in `application.properties`), supports guests and signed-in users, saves chat history
in PostgreSQL, and lets signed-in users attach files.

## Features

- **Guest chat** with a free-prompt limit, after which the client is told to sign up (`403 SIGNUP_REQUIRED`).
- **Email verification**: signing up creates an unverified account and emails a single-use link (valid 24 h). Login is
  refused (`403 EMAIL_NOT_VERIFIED`) until the link is used; opening it verifies the account and signs the user in.
- **Forgot password**: a 6-digit code is emailed (valid 10 min, 5 wrong guesses, then the code is dead). The response is
  the same whether or not the address has an account, and resending is throttled to once per 60 s per account.
- **Accounts**: sign up / log in. Passwords are hashed with BCrypt. Login returns a signed **JWT** (HS256) that the client
  sends as a bearer token. Tokens are stateless and expire after `AUTH_TOKEN_TTL_MINUTES` (default 60).
- **Saved history** for signed-in users, and **durable model memory** (the model still sees earlier turns after a restart).
- **Daily prompt limit** for signed-in users (`429 DAILY_LIMIT`).
- **Brute-force protection**: `/api/auth/**` is limited per IP per minute (`429 RATE_LIMITED`).
- **File attachments** for signed-in users: `.pdf`, `.docx` and text-based files (`.txt`, `.md`, `.csv`, `.json`, code, ...)
  up to 10 MB. The extracted text is given to the model as context (first 20,000 characters).

### How limits work

| Limit | Default | Applies to |
|---|---|---|
| `GUEST_PROMPT_LIMIT` | 20 | one guest session |
| `GUEST_IP_PROMPT_LIMIT` | 60 | one IP address per UTC day, across all guest sessions |
| `USER_DAILY_PROMPT_LIMIT` | 50 | one signed-in user per UTC day |

- Every **accepted** prompt counts, **even if the model call fails**. Requests rejected up front (blank message,
  missing file, guest attaching a file, already over the limit) do not count.
- Guest counts are kept in memory (they reset when the server restarts). User counts come from stored history.
- Behind a reverse proxy set `FORWARD_HEADERS_STRATEGY=framework` so the real client IP is used. Only enable it if the
  proxy is trusted to set `X-Forwarded-For`.

## Requirements

- Java 21
- PostgreSQL 14+ (or Docker, which the compose file uses)
- An API key and base URL for an OpenAI-compatible provider (e.g. Groq). To change the model, edit
  `spring.ai.openai.chat.options.model` in `src/main/resources/application.properties`.

## Configuration

All settings are environment variables. Locally they are read from a git-ignored `.env` file in the project root;
copy `.env.example` to `.env` and fill it in.

| Variable | Purpose | Default |
|---|---|---|
| `OpenAi_Api_Key` | API key of the model provider | required |
| `BASE_URL` | base URL of the OpenAI-compatible endpoint | required |
| `DB_URL` | JDBC URL | required (e.g. `jdbc:postgresql://localhost:5432/chatbot`) |
| `DB_USER` / `DB_PASSWORD` | database credentials; the app won't start without them | required |
| `POSTGRES_DB` / `POSTGRES_USER` / `POSTGRES_PASSWORD` | used by `docker compose` to create the database | see `.env.example` |
| `CORS_ALLOWED_ORIGINS` | comma-separated frontend origins | `http://localhost:5173` |
| `GUEST_PROMPT_LIMIT`, `GUEST_IP_PROMPT_LIMIT`, `USER_DAILY_PROMPT_LIMIT` | limits above | 20 / 60 / 50 |
| `JWT_SECRET` | key used to sign login tokens: **32+ random characters, required, no default** | required |
| `AUTH_TOKEN_TTL_MINUTES` | login token lifetime | 60 |
| `AUTH_RATE_LIMIT_PER_MINUTE` | max login/sign-up/logout calls per IP per minute | 10 |
| `MAIL_ENABLED` | `true` sends real email over SMTP; `false` only writes emails (links and codes!) to the app log: **local development only** | `false` |
| `SMTP_HOST` / `SMTP_PORT` / `SMTP_USERNAME` / `SMTP_PASSWORD` | your mail provider's SMTP settings (STARTTLS, usually port 587); required when `MAIL_ENABLED=true` | - |
| `MAIL_FROM` | sender address of the emails | `no-reply@localhost` |
| `APP_FRONTEND_URL` | public address of the web app; the verification link points at `<this>/verify-email?token=...` | `http://localhost:5173` |
| `FORWARD_HEADERS_STRATEGY` | `none` or `framework` (see above) | `none` |

Never commit `.env` or real keys and passwords.

## Run locally

1. Create the database (as a PostgreSQL admin, using the same password as `DB_PASSWORD`):
   ```sql
   CREATE USER chatbot WITH PASSWORD 'change-me';
   CREATE DATABASE chatbot OWNER chatbot;
   ```
2. Fill in `.env` (API key, base URL, DB settings, `JWT_SECRET`).
3. Start the app (tables are created automatically on first start):
   ```bash
   sh mvnw spring-boot:run
   ```
   The API listens on http://localhost:4545.

## Run with Docker

```bash
cp .env.example .env      # then set OpenAi_Api_Key, POSTGRES_PASSWORD and DB_PASSWORD (same value)
docker compose up --build
```

This starts PostgreSQL (data kept in the `pgdata` volume) and the backend on port 4545. To build only the image:
`docker build -t chatbot-backend .`

## API

Send `Authorization: Bearer <token>` for signed-in requests. Errors look like `{"error": "...", "code": "..."}`.

| Method & path | Auth | Description |
|---|---|---|
| `GET /` | - | simple "is it up" check |
| `GET /actuator/health` | - | health incl. database (no other actuator endpoint is exposed) |
| `POST /api/auth/register` | - | `{email, password}` (password 8-72 chars) -> `202`, emails a verification link. No token yet |
| `POST /api/auth/verify-email` | - | `{token}` from the emailed link -> `{token, email}` (signed in). Single use |
| `POST /api/auth/resend-verification` | - | `{email}` -> `202`, same answer whether or not the account exists |
| `POST /api/auth/login` | - | `{email, password}` -> `{token, email}`; `403 EMAIL_NOT_VERIFIED` if not verified |
| `POST /api/auth/forgot-password` | - | `{email}` -> `202`, emails a 6-digit code if the account exists |
| `POST /api/auth/reset-password` | - | `{email, otp, newPassword}` -> `204`; `400 INVALID_CODE` for a wrong/expired/used code |
| `POST /api/auth/logout` | - | no-op returning 204; the client just discards its token |
| `POST /api/chat` | optional | `{message, conversationId?, fileId?}` -> `{reply, remaining}`. Guests pass a client-generated `conversationId`; `fileId` needs sign-in |
| `GET /api/history` | required | the user's saved messages |
| `POST /api/files` | required | multipart field `file` -> `{id, name}` |

Error codes: `BAD_REQUEST` 400, `INVALID_TOKEN` 400, `INVALID_CODE` 400, `UNAUTHORIZED` 401, `EMAIL_NOT_VERIFIED` 403,
`SIGNUP_REQUIRED` 403, `NOT_FOUND` 404, `CONFLICT` 409, `FILE_TOO_LARGE` 413, `DAILY_LIMIT` 429, `RATE_LIMITED` 429,
`INTERNAL_ERROR` 500, `AI_UNAVAILABLE` 502. Unexpected errors return a generic message; details go only to the server log.

## Project layout

`src/main/java/MyFirstSpringAiModel/MyFirstSpringAiModel/`

| Package | Responsibility |
|---|---|
| `controllers` | HTTP only: validate input, delegate to a service |
| `service` | `ChatService` (LLM call), `ConversationService` (one chat turn), `AuthService`, `TokenService` / `JwtTokenService`, `FileService` |
| `policy` | `UsageLimitPolicy` implementations for guests and users |
| `extract` | `TextExtractor` implementations per file type (add a type = add a class) |
| `memory` | `RoutingChatMemoryRepository`: guest memory in RAM, user memory in PostgreSQL |
| `entity`, `repository` | JPA entities and Spring Data repositories |
| `mail` | `EmailSender` with `SmtpEmailSender` (real SMTP, async) and `LoggingEmailSender` (dev); `AccountMailer` writes the emails |
| `security` | `AuthInterceptor`: optional bearer-token authentication |
| `ratelimit` | per-IP rate limiting for the auth endpoints |
| `config`, `dto`, `exception` | wiring/properties, request/response records, error mapping |

## Tests

```bash
sh mvnw test
```

No database, API key or mail server is needed: unit tests use mocks, and one full-application test runs on in-memory H2
with the model call and the email sender stubbed. Tests never send real email; the SMTP sender is tested against an
in-process GreenMail server.

## Production checklist

- [ ] Use a real `OpenAi_Api_Key`, strong unique DB passwords, and a fresh random `JWT_SECRET`
      (e.g. `openssl rand -base64 48`).
- [ ] Set `MAIL_ENABLED=true` with real `SMTP_*` values and a `MAIL_FROM` your provider allows; set `APP_FRONTEND_URL`
      to the real site. With `MAIL_ENABLED=false`, emails (including reset codes) only go to the log.
- [ ] Send from a domain with SPF/DKIM set up, or emails may land in spam.
- [ ] Set `CORS_ALLOWED_ORIGINS` to your real frontend origin(s).
- [ ] Serve over **HTTPS** and set `FORWARD_HEADERS_STRATEGY=framework` if your proxy sets `X-Forwarded-For`.
- [ ] Do not publish the database port, and back up the PostgreSQL volume.
- [ ] Choose limits that fit your provider plan and budget.

Known limitations:

- `spring.jpa.hibernate.ddl-auto=update` only adds to the schema. Adopt migrations (e.g. Flyway) before destructive changes.
- Guest and rate-limit counters are in memory: they reset on restart and are per instance.
- Quotas are checked, then counted, so parallel requests can overshoot a limit by a few prompts.
- JWTs cannot be revoked. Logging out only discards the token client-side; changing `JWT_SECRET` invalidates all tokens.
  There is no refresh token, so users sign in again after `AUTH_TOKEN_TTL_MINUTES`.
- Scanned (image-only) or password-protected PDFs and legacy `.doc` files are not supported.
