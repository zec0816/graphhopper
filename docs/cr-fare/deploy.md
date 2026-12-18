# CR-fare: auto-deploy to Render

Two Render web services (free tier, Docker runtime) show the fare bug side by side:

| Service | Source | Expected fare, 26 Dec 23:30 MYT, STAGECOACH to BULLFROG |
|---|---|---|
| `before` | branch `cr-fare/deploy-before`: tag `v-before` plus the New Year feed, demo config and Dockerfile from master | 4.00 (Bug A) |
| `after` | `master`, redeployed by `.github/workflows/deploy.yml` | 2.00 |

The `before` branch is needed because `v-before` itself has no New Year feed
(`reader-gtfs/files/newyear-feed/`), no `reader-gtfs/config-newyear-demo.yml` and no `Dockerfile`.

## Workflow

`.github/workflows/deploy.yml` runs on every push to `master` (and by hand from the Actions tab):

1. `mvn -B package -DskipTests` with Temurin 25.
2. `docker build .` using the root `Dockerfile` (fails with a clear message until Farisya's Dockerfile is on master).
3. Reads `import_date` from `<after URL>/info`, then POSTs the Render deploy hook.
4. Waits (up to 20 min) until `/info` reports a new `import_date`, so the smoke test hits the new build.
5. Calls
   `<after URL>/route?point=Stop(STAGECOACH)&point=Stop(BULLFROG)&profile=pt&pt.earliest_departure_time=2026-12-26T15:30:00Z`
   and fails unless `paths[0].fare` ends in `2.00`.

## One-time setup

### Render (per service)

1. New, Web Service, connect `zec0816/graphhopper`, runtime **Docker**, instance type **Free**.
2. Branch: `master` for `after`, `cr-fare/deploy-before` for `before`. Dockerfile path: `./Dockerfile`.
3. Environment variable `PORT=8989` (the demo config listens on 8989).
4. For `after` only: Settings, Build & Deploy, set **Auto-Deploy** to **No** (the workflow triggers it), then copy the **Deploy Hook** URL.

### GitHub (repo admin, i.e. the owner of `zec0816/graphhopper`)

Settings, Secrets and variables, Actions:

- Secret `RENDER_AFTER_DEPLOY_HOOK` = the `after` service's deploy-hook URL.
- Variable `RENDER_AFTER_URL` = the `after` service's URL, e.g. `https://<name>.onrender.com` (no trailing slash).
