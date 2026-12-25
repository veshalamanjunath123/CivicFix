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

## Option B — Vercel frontend (proxy to Railway backend) — recommended

```
Browser ──▶ https://civicfix.vercel.app               (React static build)
                │
                ├── /         → serve React SPA
                └── /api/*    → proxy → https://<app>.up.railway.app/api/*
                                            │
                                    Spring Boot (Railway)
                                            │
                                    MySQL (Railway MySQL plugin)
```

**Same-origin via Vercel rewrites** → session/CSRF cookies work without cross-site hacks. No `VITE_API_URL` needed; no CORS changes required.

### B1. Database (Railway MySQL plugin)

Railway → Add **MySQL** plugin to the project → Railway injects `MYSQL_PUBLIC_URL`. Run `schema.sql` then `data.sql` once against it (any MySQL client — `mysql -h HOST -u USER -p DBNAME < schema.sql`).

### B2. Backend (Railway)

1. Railway → **New Project → Deploy from GitHub repo** → select `CivicFix` → set **root directory `backend`** (Dockerfile is auto-detected).
2. Add the **MySQL** plugin to the same project → set env vars:

   | Variable | Value |
   |---|---|
   | `DB_USERNAME` | MySQL user (from Railway MySQL plugin) |
   | `DB_PASSWORD` | MySQL password (from Railway MySQL plugin) |
   | `SPRING_DATASOURCE_URL` | `jdbc:mysql://HOST:PORT/civicfix_db?useSSL=true&serverTimezone=UTC` (convert Railway's `mysql://` URL) |
   | `COOKIE_SECURE` | `true` |

   Note: CORS/cookie SameSite vars can be left default — Vercel proxy makes the app same-origin, so `Lax` is fine.

3. **Upload persistence caveat**: Railway containers have ephemeral disks — complaint photos are lost on redeploy. For a demo this is acceptable; for persistence add a Railway Volume mounted at `/app/uploads` and set the storage path accordingly.

4. Deploy → **Networking → Generate Domain** on port 8080 → copy the URL (e.g. `https://backend-xxx.up.railway.app`).

### B3. Frontend (Vercel)

```bash
cd frontend
vercel login
vercel --prod
```

- **Root directory**: `frontend` (Vercel auto-detects Vite; `vercel.json` already contains the `/api` proxy rewrite).
- **No `VITE_API_URL` needed** — the proxy makes `/api` requests same-origin.
- **Important**: edit `frontend/vercel.json` and replace the backend URL with your actual Railway domain (the rewrite target).

### B4. Verify

1. Open the Vercel URL → register a citizen → login → submit a complaint with photo.
2. Login as `admin@civicfix.app` / `Admin@123` → verify → assign → staff start/complete with photos.
3. Check browser DevTools → Network: `/api` requests go to the Vercel domain (same-origin), `JSESSIONID`/`XSRF-TOKEN` cookies are `HttpOnly; SameSite=Lax`.

## Production checklist

- [ ] `DB_PASSWORD`/`DB_USERNAME` via env vars — never in the repo or command history
- [ ] `COOKIE_SECURE=true` (HTTPS only)
- [ ] Demo accounts removed or passwords rotated (`data.sql` is dev-only)
- [ ] `uploads/` writable **and persistent** (ephemeral disks lose attachments on redeploy)
- [ ] `schema.sql`/`data.sql` run once; migrations in `db/` applied if upgrading
- [ ] `npm run build` succeeds; no dev-only code paths
- [ ] HTTPS terminated (cookie `Secure` + browser security)
- [ ] No secrets in Git history — `.env` files are git-ignored

## What is NOT included

`backend/Dockerfile` is included for containerized hosts (Railway/Render). The app runs anywhere a JDK + MySQL + static file server exist.
