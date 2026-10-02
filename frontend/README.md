# LLM Summarizer — Frontend

Next.js 15 (App Router, TypeScript) UI for the LLM Summarizer. Paste text, pick a
target length, and view the schema-validated summary with a sentiment badge and
keyword chips.

## How it works
The browser calls this app's own server route `app/api/summarize/route.ts`, which
proxies the request to the Spring Boot backend. Running the call server-side means
the browser never deals with CORS and the backend URL stays out of the client bundle.

```
Browser → /api/summarize (Next.js server route) → Spring Boot /api/v1/summarize
```

## Configuration
| Env | Default | Purpose |
|---|---|---|
| `BACKEND_URL` | `http://localhost:8082` | Base URL of the Spring Boot backend |

Copy `.env.local.example` to `.env.local` to override locally.

## Develop
```bash
npm install
cp .env.local.example .env.local   # optional; only if backend isn't on localhost:8082
npm run dev                        # http://localhost:3000
```
The backend must be running (see the root README — `mvn spring-boot:run`, or
`docker compose up` to run both together).

## Build & checks
```bash
npm run build   # production build; also runs type-check + lint
npm run lint     # lint only
```
The production build uses `output: "standalone"`, so the Docker image runs the
generated `.next/standalone/server.js`.

## Structure
```
app/
├── page.tsx              summarization UI (client component)
├── api/summarize/route.ts   server-side proxy to the backend
├── types.ts              shared request/response types
├── layout.tsx            root layout
└── globals.css           styles
Dockerfile                multi-stage build → standalone runtime image
```

## Notes
`npm audit` reports transitive advisories in `postcss` and `sharp` pulled in by the
Next.js toolchain. They are off this app's runtime path (no `next/image`, no
untrusted CSS processing); `npm audit fix --force` would downgrade/break Next.js, so
they are intentionally left on the current stable Next.js release.
