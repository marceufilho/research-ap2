# CI/CD Demo — IBMEC Research Stars

A self-contained CI/CD demo that boots the whole stack with **one command**, where
**Jenkins** orchestrates a pipeline that:

1. **Unit tests** — runs the existing backend JUnit tests (`mvn -B test`).
2. **Seed course** — logs in as admin and makes sure at least one course exists (idempotent).
3. **Selenium** — registers a professor through the **real UI**.
4. **JMeter** — runs a small load test against the backend.
5. **InfluxDB → Grafana** — pushes build metrics so a provisioned dashboard lights up.

Everything new lives under `ci/` plus `Jenkinsfile` and `docker-compose.ci.yml` at the repo
root. **No existing test, Dockerfile, or compose file was modified** — they are reused as build
contexts.

---

## 1. One command to bring it up

From the repository root:

```bash
docker compose -f docker-compose.ci.yml up --build
```

The first run is slow: it builds the app images, builds the Jenkins image (installs Maven +
JMeter + plugins), and downloads Maven dependencies on the first `mvn test`. Subsequent runs
are fast (caches live in named volumes).

To stop (keeping data):

```bash
docker compose -f docker-compose.ci.yml down
```

To wipe everything and start clean (fresh H2 DB, fresh Jenkins, fresh metrics):

```bash
docker compose -f docker-compose.ci.yml down -v
```

---

## 2. URLs, ports & credentials

| Service     | URL                              | Notes                                              |
|-------------|----------------------------------|----------------------------------------------------|
| Jenkins     | http://localhost:8081            | login **admin / admin**                            |
| Grafana     | http://localhost:3000            | login **admin / admin**                            |
| Frontend    | http://localhost:5180            | the app UI (nginx) — 5180 to avoid the dev/prod app|
| Backend API | http://localhost:8090/api/v1     | `GET /api/v1/courses` is public — 8090 to avoid dev/prod |
| InfluxDB    | http://localhost:8086            | database `jenkins` (auto-created)                  |
| Selenium    | http://localhost:4444            | Grid console; watch the browser at :7900           |
| Chrome view | http://localhost:7900            | noVNC, password `secret` (live browser view)       |

> Host ports 8090/5180 are deliberately offset from the existing dev/prod stack (8080/5173)
> so this CI demo can run **alongside** it. Containers always talk to each other by service
> name (`backend:8080`, `frontend:80`), so these host ports never affect the pipeline.

App demo credentials (seeded at runtime by `DataInitializer`):

- **Admin:** `admin@ibmec.br` / `admin123`

> The only "secrets" are these existing demo credentials plus `admin/admin` for the Jenkins and
> Grafana UIs. Change them before using any of this outside a local demo.

---

## 3. Boot order & what to wait for

`docker compose` starts everything at once; the pipeline tolerates ordering:

1. **backend** comes up and seeds the admin user + a few default courses.
2. **frontend** (nginx) starts and proxies `/api/` to `backend:8080`.
3. **selenium**, **influxdb**, **grafana** start in parallel.
4. **jenkins** takes the longest on first boot (plugins + JCasC). When the log shows
   `Jenkins is fully up and running`, the pre-wired job exists.

The pipeline's **Seed course** stage actively waits (`curl` retry loop) until the backend
answers, so you don't have to time anything precisely.

---

## 4. The jobs (one "everything" pipeline + three standalone)

JCasC auto-creates **four** jobs, all pre-wired (no clicking, no Git):

| Job | What it runs | Needs the app up? |
|-----|--------------|-------------------|
| **`research-stars-ci`** | the **full** pipeline: JUnit → seed course → Selenium → JMeter | yes |
| **`junit-backend-tests`** | only `mvn -B test` (backend JUnit) | no |
| **`selenium-ui-test`** | only the Selenium UI registration test (seeds a course first) | yes |
| **`jmeter-load-test`** | only the JMeter smoke load test | yes |

All four read their pipeline from the repo (`Jenkinsfile` for the full one;
`ci/pipelines/Jenkinsfile.{junit,selenium,jmeter}` for the standalone ones) and **all four push
metrics to InfluxDB**, tagged by job name (`project_name`), so they share the Grafana dashboard.

The three standalone jobs share the same "wait for backend + seed a course" step via
`ci/scripts/seed-course.sh`, so there is no duplicated logic.

### Trigger a run

There is **no auto-trigger** (keeps the demo predictable). Run any job by hand:

1. Open **http://localhost:8081**, log in `admin / admin`.
2. Open a job (e.g. **`research-stars-ci`**, or a single-purpose one like **`selenium-ui-test`**).
3. Click **Build Now**.
   - Tip: for Selenium, open **http://localhost:7900** (password `secret`) to watch Chrome fill in
     the registration form live.

Every job's `post { always }` step writes metrics to InfluxDB (success or failure).

---

## 5. View the Grafana dashboard

1. Open **http://localhost:3000**, log in `admin / admin`.
2. Go to **Dashboards → Jenkins Build Metrics**.
3. The dashboard breaks results down **per job** so you can see each item separately:
   - **A status tile per job** (`research-stars-ci`, `junit-backend-tests`, `selenium-ui-test`,
     `jmeter-load-test`) showing the last result — green **SUCCESS** / red **FAILED**.
   - **Build duration per job** — one line per job over time.
   - **Builds per job** — how many builds each job ran in the range.
   - **Recent builds** table with a **job** column.
4. Use the **Job** dropdown (top-left) to filter to one or more jobs; it defaults to *All*.
   Run jobs a few more times to grow the trend lines.

Further down, two more sections show the actual test results:

- **JUnit test results** — *passed vs failed per build* (green = passed, red = failed) and a
  *latest result per job* table (e.g. `junit-backend-tests` 63 passed / 0 failed,
  `selenium-ui-test` 1 / 0). Sourced from `jenkins_data.tests_total/tests_failed/tests_skipped`.
- **JMeter load test** — *response time* (average / median / 90th pct / max, ms) and a
  *samples & errors* tile (total samples, error count, error %). Sourced from the
  `performance_data` measurement the Performance plugin writes from the JMeter `.jtl`.

### Verifying the metric field names

The Jenkins InfluxDB plugin (v6) writes a `jenkins_data` measurement. The dashboard was built and
**verified against the real fields** this plugin emits — `build_time` (ms), `build_number`,
`build_result_ordinal` (0 = SUCCESS), plus a `build_result` tag (`SUCCESS`/`FAILURE`). The plugin
also writes `performance_data` (JMeter), `metrics_data`, `agent_data` and `changelog_data`, which
you can chart too. If you ever need to re-confirm field names (e.g. after a plugin upgrade):

```bash
docker compose -f docker-compose.ci.yml exec influxdb \
  influx -database jenkins -execute 'SHOW MEASUREMENTS'

docker compose -f docker-compose.ci.yml exec influxdb \
  influx -database jenkins -execute 'SHOW FIELD KEYS FROM jenkins_data'

docker compose -f docker-compose.ci.yml exec influxdb \
  influx -database jenkins -execute 'SELECT * FROM jenkins_data ORDER BY time DESC LIMIT 1'
```

Then edit `ci/grafana/dashboards/jenkins-build-metrics.json` if needed (per-stage timing panels
can be added if the plugin emits stage fields in your version).

> **Multiple jobs, one dashboard:** all four jobs write to the same `jenkins_data` measurement,
> distinguished by the `project_name` tag (the job name). The dashboard shows builds from every
> job. To see them per-job, query e.g.
> `SELECT build_time FROM jenkins_data WHERE "project_name" = 'selenium-ui-test'`, or add a
> `project_name` template variable to the dashboard.

---

## 6. How it fits together (architecture)

```
                       docker network: ci-net
  ┌───────────┐   build src copy   ┌───────────┐   mvn test / curl / jmeter
  │  ./ (repo)│ ───(File System ──▶│  jenkins  │────────────┐
  │  :/repo:ro│      SCM copy)     │  :8080    │            │
  └───────────┘                    └─────┬─────┘            ▼
                                         │           ┌─────────────┐
                       influxDbPublisher │           │   backend   │ :8080  (app under test)
                                         ▼           └──────┬──────┘
                                   ┌──────────┐             │ /api proxy
                                   │ influxdb │ :8086       ▼
                                   └────┬─────┘      ┌─────────────┐
                                        │            │  frontend   │ :80   (nginx + React)
                                        ▼            └──────┬──────┘
                                   ┌──────────┐             ▲ drives UI
                                   │ grafana  │ :3000       │
                                   └──────────┘      ┌─────────────┐
                                                     │  selenium   │ :4444 (Chrome)
                                                     └─────────────┘
```

- **No docker-in-docker, no docker socket.** Jenkins tests the already-running containers over
  the network by service name.
- **Jenkins gets the code via "File System SCM"**: the repo is bind-mounted read-only at `/repo`
  and copied into each build's workspace. No Git, no push required.

---

## 7. Files in this demo

```
docker-compose.ci.yml                         # brings up the whole stack
Jenkinsfile                                   # the FULL pipeline (research-stars-ci)
ci/
├── README.md                                 # this file
├── jenkins/
│   ├── Dockerfile                            # Jenkins + JDK21 + Maven + JMeter + curl/jq
│   ├── plugins.txt                           # pipeline, junit, performance, influxdb, job-dsl, ...
│   └── casc.yaml                             # JCasC: admin user, InfluxDB target, the 4 jobs
├── pipelines/                                # the three standalone job pipelines
│   ├── Jenkinsfile.junit                     # junit-backend-tests
│   ├── Jenkinsfile.selenium                  # selenium-ui-test
│   └── Jenkinsfile.jmeter                    # jmeter-load-test
├── scripts/
│   └── seed-course.sh                        # shared wait-for-backend + idempotent seed
├── selenium/
│   ├── pom.xml                               # tiny selenium-java + JUnit 5 project
│   └── src/test/java/.../RegisterProfessorTest.java
├── jmeter/
│   └── courses_smoke.jmx                     # 5-user GET /api/v1/courses smoke load test
└── grafana/
    ├── provisioning/datasources/influxdb.yml # auto-create InfluxDB datasource
    ├── provisioning/dashboards/dashboards.yml# auto-load dashboards from folder
    └── dashboards/jenkins-build-metrics.json # the dashboard
```

---

## 8. Trade-offs & notes (kept deliberately simple)

- **File System SCM** copies the repo into the workspace each build. We exclude
  `target/`, `node_modules/`, `data/`, `.git/` to keep the copy quick. It tests the *local* code
  with zero external dependencies (no GitHub push). Trade-off: it's a copy, not a live mount.
- **Plugin versions are not pinned** (`plugins.txt` lists IDs only). `jenkins-plugin-cli` resolves
  a mutually-compatible set for the chosen LTS — simplest and avoids version-lock conflicts. For
  fully reproducible builds you could pin `id:version` later.
- **JMeter targets `GET /api/v1/courses`** (public, read-only) on purpose: it avoids the
  unique-email / course-id juggling that load-testing `register` would require, while still
  demonstrating JMeter-through-Jenkins. To load-test register instead, inject a unique
  `email`+`lattesUrl` per request (`__UUID`/`__time`) and pass the seeded course id as `-Jcourse=...`.
- **Courses are already seeded** by the app (`DataInitializer` adds CC/ESW/SI/ADM/DIR), so the
  "Seed course" stage is effectively an idempotent safety net and the Selenium dropdown is always
  populated. The stage still demonstrates the admin login + courses API.
- **The backend image has no curl/wget**, so there's no container healthcheck; the pipeline waits
  for readiness itself with a `curl` retry loop. Simpler than modifying the (off-limits) Dockerfile.
- **H2 data is on an ephemeral named volume** (`ci-backend-data`); `down -v` resets it.

---

## 9. Runbook / one-time actions

1. `docker compose -f docker-compose.ci.yml up --build` and wait for Jenkins to report
   *fully up and running* (first boot is the slow one).
2. Jenkins **http://localhost:8081** (`admin/admin`) → job **research-stars-ci** → **Build Now**.
3. Watch stages go green (optionally view Chrome at **http://localhost:7900**, pwd `secret`).
4. Grafana **http://localhost:3000** (`admin/admin`) → **Jenkins Build Metrics**.
5. (Once) verify InfluxDB field names with the `influx` commands in §5 and tweak the dashboard
   JSON only if your plugin version uses different field names.

### Troubleshooting

- **Job missing in Jenkins** → JCasC/Job DSL didn't apply. Check logs:
  `docker compose -f docker-compose.ci.yml logs jenkins | grep -i -E "casc|job dsl|FSSCM|error"`.
- **Selenium stage fails to reach the app** → make sure the **frontend** and **backend** containers
  are up; the test uses `http://frontend` and the browser runs in the `selenium` container.
- **Grafana panel empty** → run the pipeline at least once, then verify field names (§5).
- **Unit tests fail** → that reflects the real state of the repo's tests; this demo only *runs*
  them, it does not modify them.
