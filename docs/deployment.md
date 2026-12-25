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

## Option B — Split hosting (e.g. Render/Railway backend + static host)

- Deploy the jar to any Java host (set the same env vars).
- Deploy `frontend/dist` to Netlify/Vercel/GitHub Pages.
- Set `VITE_API_URL=https://api.your-domain.com` at build time.
- **Required backend change for split origin**: add the frontend origin to `SecurityConfig` CORS `allowedOrigins` (e.g. `https://yourapp.netlify.app`) — credentials are already enabled, and `SameSite=Lax` cookies work for top-level navigations; if login POSTs fail cross-site, switch cookie `same-site` to `None` **only** with `secure=true`.

## Production checklist

- [ ] `DB_PASSWORD`/`DB_USERNAME` via env vars — never in the repo or command history
- [ ] `COOKIE_SECURE=true` (HTTPS only)
- [ ] Demo accounts removed or passwords rotated (`data.sql` is dev-only)
- [ ] `uploads/` directory writable by the app user; back it up
- [ ] `schema.sql`/`data.sql` run once; migrations in `db/` applied if upgrading
- [ ] `npm run build` succeeds; no dev-only code paths
- [ ] HTTPS terminated (cookie `Secure` + browser security)
- [ ] No secrets in Git history — `.env` files are git-ignored

## What is NOT included

Dockerfiles/CI pipelines were intentionally not added (out of scope). The app runs anywhere a JDK + MySQL + static file server exist.
