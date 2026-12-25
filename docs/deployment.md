# CivicFix — Deployment Guide

CivicFix is a classic two-tier app: **Spring Boot API + MySQL** on the backend, **static React build** on the frontend. The simplest production topology is a single VM (or two) — no containers/orchestration needed.

## Option A — Single server (simplest, recommended for portfolio)

```
Internet ──▶ Nginx (TLS, :443)
               ├── /            → frontend/dist (static files)
               └── /api/*       → proxy_pass http://localhost:8080
                                        │
                                   Spring Boot jar
                                        │
                                   MySQL (localhost or managed DB)
```

### Steps

1. **MySQL**: create `civicfix_db` + dedicated user (see README → Installation). Run `schema.sql` + `data.sql` **once** — then remove/rotate the demo accounts.

2. **Backend**: build the jar and run with env vars:

   ```bash
   cd backend
   mvn clean package -DskipTests
   java -jar target/civicfix-backend-*.jar \
     --spring.datasource.username=civicfix \
     --spring.datasource.password='STRONG_PASSWORD' \
     --server.servlet.session.cookie.secure=true
   ```

   Or export `DB_USERNAME`, `DB_PASSWORD`, `COOKIE_SECURE=true` as environment variables (preferred — nothing secret on the command line).

3. **Frontend**: build with the API URL baked in:

   ```bash
   cd frontend
   VITE_API_URL=https://your-domain.com   # or leave empty if same-origin via proxy
   npm run build                          # output: dist/
   ```

   Copy `dist/` to the web root (e.g. `/var/www/civicfix`).

4. **Nginx** (example):

   ```nginx
   server {
     listen 443 ssl;
     server_name your-domain.com;
     root /var/www/civicfix;
     index index.html;

     location /api/ {
       proxy_pass http://localhost:8080;
       proxy_set_header Host $host;
       proxy_set_header X-Forwarded-Proto $scheme;
     }
     location / {
       try_files $uri /index.html;   # SPA fallback for React Router
     }
   }
   ```

   Because frontend and API share an origin through the proxy, the session cookie + CSRF cookie flow works with no CORS at all — you can even drop the dev CORS origins for production by leaving `allowedOrigins` as-is (it only *adds* localhost entries; same-origin requests don't need CORS).

5. **Run as services**: `systemd` units for `java -jar …` and `nginx`, or PM2/`nohup` for a quick demo.

## Option B — Vercel frontend + Railway/Render backend (free-tier friendly)

```
Browser ──▶ https://civicfix.vercel.app          (React static build)
                │  XHR withCredentials + X-XSRF-TOKEN
                ▼
        https://<app>.up.railway.app/api/*       (Spring Boot, Dockerfile)
                │
        MySQL (Railway MySQL plugin / TiDB Cloud / Aiven)
```

Cross-site cookies require **SameSite=None + Secure** on both the session and CSRF cookies — both are now env-configurable.

### B1. Database (pick one)

- **Railway**: create project → add **MySQL** plugin → note `MYSQL_PUBLIC_URL`/`DATABASE_URL`.
- **TiDB Cloud / Aiven**: create a free MySQL-compatible DB → note host/port/user/password.
- Run `schema.sql` then `data.sql` once against it (any MySQL client — `mysql -h HOST -u USER -p DBNAME < schema.sql`).

### B2. Backend (Railway example — Render works the same with the included `backend/Dockerfile`)

1. Railway → **New Project → Deploy from GitHub repo** → select `CivicFix` → set **root directory `backend`** (Dockerfile is auto-detected).
2. Add the **MySQL** plugin to the same project → Railway injects `MYSQL_PUBLIC_URL`; reference it or set vars manually:

   | Variable | Value |
   |---|---|
   | `DB_USERNAME` | MySQL user |
   | `DB_PASSWORD` | MySQL password |
   | `SPRING_DATASOURCE_URL` | `jdbc:mysql://HOST:PORT/civicfix_db?useSSL=true&serverTimezone=UTC` (Railway gives a `MYSQL_PUBLIC_URL` in `mysql://` form — convert it) |
   | `COOKIE_SECURE` | `true` |
   | `SESSION_COOKIE_SAMESITE` | `None` |
   | `APP_CSRF_COOKIE_SAMESITE` | `None` |
   | `APP_CORS_ALLOWED_ORIGINS` | `https://<your-app>.vercel.app` |

   > Env mapping: `app.cors.allowed.origins` → `APP_CORS_ALLOWED_ORIGINS`, `app.csrf.cookie.samesite` → `APP_CSRF_COOKIE_SAMESITE` (comma-separated for the origins list).

3. **Upload persistence caveat**: Railway/Render containers have ephemeral disks — complaint photos are lost on redeploy. For a demo this is acceptable; for persistence add a Railway Volume mounted at `/app/uploads` and set the storage path accordingly, or accept re-uploads.

### B3. Frontend (Vercel)

```bash
cd frontend
vercel login
vercel --prod          # or connect the GitHub repo in the Vercel dashboard
```

- **Root directory**: `frontend` (Vercel auto-detects Vite; `vercel.json` already contains the SPA rewrite).
- **Environment variable** (Project → Settings → Environment Variables, then redeploy):

  | Variable | Value |
  |---|---|
  | `VITE_API_URL` | `https://<your-app>.up.railway.app` (no trailing `/api` — axios base URL) |

  Wait — check `axiosConfig.js`: `baseURL = VITE_API_URL || ''` and API modules call e.g. `api.post('/api/auth/login')`, so `VITE_API_URL` must be the **origin only** (`https://xxx.up.railway.app`).

### B4. Verify

1. Open the Vercel URL → register a citizen → login → submit a complaint with photo.
2. Login as `admin@civicfix.app` / `Admin@123` → verify → assign → staff start/complete with photos.
3. Check browser DevTools → Network: requests go cross-origin with `withCredentials`, `X-XSRF-TOKEN` header present, `JSESSIONID`/`XSRF-TOKEN` cookies have `Secure; SameSite=None`.

### Troubleshooting cross-site auth

- **Login succeeds but next request is 401** → session cookie not stored: confirm `COOKIE_SECURE=true` and `SESSION_COOKIE_SAMESITE=None` on the backend, and the Vercel site is HTTPS.
- **403 on POST but GET works** → CSRF cookie/header mismatch: confirm `APP_CSRF_COOKIE_SAME_SITE=None` and that the Vercel origin exactly matches `APP_CORS_ALLOWED_ORIGINS` (no trailing slash).
- **CORS error in console** → origin mismatch; Vercel preview deploys get random `*.vercel.app` subdomains — add them or use only the production domain.

## Production checklist

- [ ] `DB_PASSWORD`/`DB_USERNAME` via env vars — never in the repo or command history
- [ ] `COOKIE_SECURE=true` (HTTPS only)
- [ ] `SESSION_COOKIE_SAMESITE=None` + `APP_CSRF_COOKIE_SAMESITE=None` when frontend/backend are on different sites
- [ ] `APP_CORS_ALLOWED_ORIGINS` set to the exact frontend origin(s)
- [ ] Demo accounts removed or passwords rotated (`data.sql` is dev-only)
- [ ] `uploads/` writable **and persistent** (ephemeral disks lose attachments on redeploy)
- [ ] `schema.sql`/`data.sql` run once; migrations in `db/` applied if upgrading
- [ ] `npm run build` succeeds; no dev-only code paths
- [ ] HTTPS terminated (cookie `Secure` + browser security)
- [ ] No secrets in Git history — `.env` files are git-ignored

## What is NOT included

`backend/Dockerfile` is included for containerized hosts (Railway/Render). The app runs anywhere a JDK + MySQL + static file server exist.
