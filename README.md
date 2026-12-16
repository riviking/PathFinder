# PathFinder: Centralized Internship Opportunity Dissemination Platform

University of Kelaniya, Career Guidance Unit (CGU). Group 31.

CGU staff publish internship notices (with a flyer image) in one place. Students browse and filter them, choose the job categories they care about, and get an email when a matching notice is published.

## Parts

| Part | Folder | Port | Database | Main owner |
|---|---|---|---|---|
| user-service (accounts, JWT, profiles, saved posts, reminder and notice emails) | `services/user-service` | 8081 | MongoDB Atlas `user_db` | Rivindu |
| intern-service (notices, categories, flyers) | `services/intern-service` | 8082 | MongoDB Atlas `intern_db` (flyer images in GridFS) | Hijaz and Yoosuf |
| chat-service (private student, staff and admin chat) | `services/chat-service` | 8083 | MongoDB Atlas `chat_db` (`CHAT_MONGODB_URI`) | Hijaz |
| frontend (React + Vite) | `frontend` | 5173 | none | all |

Each service has its own Atlas database. Docker and PostgreSQL are no longer used.

## Requirements

- Java 21 (the Maven wrapper `mvnw` is included, no separate Maven needed)
- Node.js 20+
- A MongoDB Atlas database user, with your IP address allowed in Atlas **Network Access**
- A Gmail account with an **App Password** (only if you want real emails)

## Settings: one `.env` file per service

Both services read `.env` from **the folder you run them in**, so start each service from its own folder. `.env` files are ignored by git. **Never commit them and never paste them in chat.**

`services/user-service/.env`

```
MONGODB_URI=mongodb+srv://<user>:<password>@<cluster-host>/user_db?retryWrites=true&w=majority
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=<your gmail address>
MAIL_PASSWORD=<gmail app password>
MAIL_AUTH=true
MAIL_STARTTLS=true
```

`services/intern-service/.env`

```
MONGODB_URI=mongodb+srv://<user>:<password>@<cluster-host>/intern_db?retryWrites=true&w=majority
```

URL-encode special characters in the password. Without `MONGODB_URI`, user-service falls back to `localhost:27017` and intern-service stops with "The connection string is invalid". Without the `MAIL_*` lines, user-service tries `localhost:1025` and emails fail.

Optional settings (defaults are for development only; change them when deploying): `JWT_SECRET`, `INTERNAL_KEY` (must be the same in both services), `app.frontend-url` (used in the notice link inside emails, default `http://localhost:5173`).

## Run it locally

Open three terminals (a fourth for chat-service, see `services/chat-service/README.md`; `start-pathfinder.bat` starts everything).

```powershell
# 1. user-service
cd services\user-service
.\mvnw.cmd spring-boot:run

# 2. intern-service
cd services\intern-service
.\mvnw.cmd spring-boot:run

# 3. frontend
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. The Vite dev server forwards `/api/notices`, `/api/admin/notices`, `/api/categories` and `/api/flyers` to port 8082 (intern-service), `/ws` to port 8083 (chat-service) and every other `/api` call to port 8081 (user-service). A 502 or `ECONNREFUSED` in the Vite terminal means the target service is not running.

## Test data

`seed/` has the test data. For user-service accounts, run `.\seed\seed-atlas.ps1` (needs MongoDB Database Tools and mongosh). For the notice data, follow the Atlas import steps in [`seed/README.md`](seed/README.md). The flyer image files are in `seed/flyers/` and are marked "DEMO DATA - NOT A REAL VACANCY".

Every test account uses the password `ChangeMe123!`.

| Role | Email |
|---|---|
| Admin | `admin@example.com` |
| Staff | `staff1@example.com`, `staff2@example.com` |
| Student | `student01@example.com` ... `student10@example.com` |

The seeded student emails end in `@example.com`, which is a fake domain. When a notice is published, Gmail returns "Address not found" bounce messages for them to the sender's inbox. This is normal. To test real emails, register a student with a real address and choose a job category in Profile settings.

## How publishing and email work

1. Staff or Admin publishes a notice in intern-service (`PATCH /api/admin/notices/{id}/publish`).
2. intern-service calls user-service (`POST /internal/notices/published`, header `X-Internal-Key`).
3. user-service finds the students who selected the notice's category and sends each one an email in the background (title, company, deadline, link to the notice). One email dispatch is stored per notice, so a student gets at most one email for it.
4. The reminder emails for My Internships are sent by a scheduled job that runs every minute.

If user-service is down, the notice is still published; the email step only logs a warning.

## Main APIs

user-service (port 8081)

- `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/users/me`
- `PUT /api/profile/categories`, `GET /api/profile/saved`, `PUT` and `DELETE /api/saved/{noticeId}`
- `GET`, `POST /api/admin/staff` and `PATCH /api/admin/staff/{id}/active` (Admin only)
- `POST /internal/notices/published` (only for intern-service)

intern-service (port 8082)

- Public: `GET /api/notices`, `GET /api/notices/{noticeId}`, `GET /api/categories`, `GET /api/flyers/{noticeId}` with `/image` and `/download`
- Staff and Admin: `/api/admin/notices` (list, create, edit, delete a draft), `PATCH .../publish`, `PATCH .../close`, and `.../flyer` (upload, replace, delete)

The student list only returns Published notices whose deadline has not passed.

## Tests

```powershell
cd services\intern-service
.\mvnw.cmd test

cd ..\user-service
.\mvnw.cmd test
```

The user-service tests use the database in `MONGODB_URI`. Check them before running against a database that holds data you want to keep.

## Team rules

- Branches: `<name>/<task>` (for example `rivindu/login-pages`), one pull request per task.
- Review circle: Rivindu's pull requests are reviewed by Yoosuf, Yoosuf's by Hijaz, Hijaz's by Rivindu.
- Do not commit secrets (`.env`, passwords, App Passwords). If a secret was shared by mistake, change it in Atlas or Google immediately.
- IDs shared between services are plain text: job category = slug (`software-it`), notice = text id, user = hex string.
