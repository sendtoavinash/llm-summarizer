# LLM Summarizer (Fullstack)

A fullstack LLM-powered text summarizer:

- **Frontend:** Next.js (App Router, TypeScript) — paste text, pick a target length, get a structured summary.
- **Backend:** Spring Boot (WebFlux, Java 21) — calls an OpenAI-compatible chat API, strictly validates the JSON output, retries on hallucinated/malformed responses, and is tuned for latency and cost.

The backend returns a schema-validated object every time or a meaningful HTTP error — never free-form model text.

---

## Architecture

```
Next.js (localhost:3000)
  └─ /api/summarize  (server route, proxies + hides backend URL)
        └─ Spring Boot (localhost:8082)  POST /api/v1/summarize
              ├─ SummaryRequest validation (size + range guards)
              ├─ PromptTemplateService  (few-shot prompt from .st template)
              ├─ OpenAIService          (WebClient call, mock toggle, caching)
              ├─ SummaryResponseValidator (strict JSON schema enforcement)
              └─ retry-on-hallucination + timeout/5xx/429 backoff
```

---

## Backend

### Strict JSON schema validation
`SummaryResponseValidator` parses the raw model output with Jackson and enforces:
- Valid JSON object (strips markdown fences / surrounding prose first).
- `summary`: non-blank string.
- `sentiment`: must be one of `POSITIVE`, `NEUTRAL`, `NEGATIVE` (a real enum — anything else is rejected).
- `keywords`: array of 3–5 non-empty strings.

Any violation throws `SchemaValidationException`.

### Retries for hallucinated outputs
`OpenAIService` retries with exponential backoff (`openai.max-retries`, default 2) when:
- The model returns schema-invalid output (`SchemaValidationException`) — i.e. a hallucination.
- The call times out, or the upstream returns 5xx / 429.

Non-retryable errors surface immediately. After retries are exhausted on invalid output, the API returns **422**.

### Latency & cost tuning
- **In-memory cache** (Caffeine, 1h TTL, max 1000 entries): identical `(text, maxLength)` requests skip the LLM entirely. Verified via a "Cache hit" log on repeat calls.
- **Input guard:** `text` capped at 5000 chars via bean validation (`@Size` on `SummaryRequest`), rejected with 400 before any tokens are spent.
- **Token/model knobs:** `openai.model`, `openai.max-tokens`, `openai.temperature` bound cost and response time. Default model `gpt-4o-mini` favors low latency/cost.
- **Non-blocking I/O:** WebFlux event loop handles long LLM calls without tying up threads.

### Mock mode
No API key required to run locally. Mock mode auto-enables when `OPENAI_API_KEY` is unset/`demo-key`, or force it with `OPENAI_MOCK=true`. It returns a deterministic, schema-valid response so the full pipeline (validation, caching, error handling) can be exercised offline.

### Configuration (`application.yml` / env)
| Property | Env | Default | Purpose |
|---|---|---|---|
| `openai.api-key` | `OPENAI_API_KEY` | `demo-key` | API credential |
| `openai.base-url` | — | `https://api.openai.com/v1` | OpenAI-compatible API base URL |
| `openai.model` | — | `gpt-4o-mini` | Cost/latency lever |
| `openai.max-tokens` | — | `300` | Hard cost cap |
| `openai.temperature` | — | `0.2` | Determinism |
| `openai.timeout` | — | `15s` | Per-call timeout |
| `openai.max-retries` | — | `2` | Hallucination/transient retries |
| `openai.mock` | `OPENAI_MOCK` | `false` | Force offline mock |

### API

`POST /api/v1/summarize`
```json
{ "text": "Long raw text...", "maxLength": 100 }
```
Response:
```json
{ "summary": "Concise summary...", "sentiment": "NEUTRAL", "keywords": ["tech", "java", "spring"] }
```
Errors: `400` (invalid request), `422` (model output failed schema after retries), `429` (upstream rate limit), `504` (timeout), `502` (upstream error).

`GET /api/v1/health` → `OK`

### Run the backend
```bash
# Mock mode (no key needed)
OPENAI_MOCK=true mvn spring-boot:run

# Real OpenAI
export OPENAI_API_KEY=sk-...
mvn spring-boot:run

# Docker
docker build -t llm-summarizer .
docker run -e OPENAI_API_KEY=sk-... -p 8082:8082 llm-summarizer
```

---

## Frontend

Next.js 15 (App Router, TypeScript). The UI at `/` has a textarea, a target-length slider, live char count against the 5000 limit, and renders the summary with a sentiment badge and keyword chips. It calls its own server route `/api/summarize`, which proxies to the Spring Boot backend — so the browser never needs CORS and the backend URL stays server-side.

See [`frontend/README.md`](frontend/README.md) for frontend-specific details.

### Run the frontend
```bash
cd frontend
cp .env.local.example .env.local   # set BACKEND_URL if not localhost:8082
npm install
npm run dev                        # http://localhost:3000
```

Build / lint / type-check:
```bash
npm run build
```

> Security note: `npm audit` reports transitive advisories in `postcss` and `sharp` pulled in by the Next.js toolchain. They are not on this app's runtime path (no `next/image`, no untrusted CSS processing) and `npm audit fix --force` would downgrade/break Next.js, so they are intentionally left pinned to the current stable Next.js release.

---

## Project structure
```
llm-summarizer/
├── Dockerfile
├── docker-compose.yml
├── pom.xml
├── src/main/java/com/avinash/llm/
│   ├── config/      OpenAIProperties, AppConfig (WebClient + Caffeine cache), CorsConfig
│   ├── controller/  SummarizationController, GlobalExceptionHandler, ApiError
│   ├── model/       SummaryRequest, SummaryResponse, Sentiment
│   └── service/     OpenAIService, PromptTemplateService, SummaryResponseValidator, SchemaValidationException
├── src/main/resources/
│   ├── application.yml
│   └── prompt/summarization_prompt.st   (few-shot template)
├── src/test/java/com/avinash/llm/service/  (validator + service JUnit tests)
└── frontend/        Next.js app (App Router, TypeScript)
    ├── Dockerfile   (standalone runtime image)
    └── app/
        ├── page.tsx            summarization UI
        ├── api/summarize/route.ts   backend proxy
        ├── types.ts
        ├── layout.tsx
        └── globals.css
```

## Run both with Docker Compose
```bash
# Mock mode (no key needed) — backend runs the deterministic stub
docker compose up --build

# With a real OpenAI key
OPENAI_API_KEY=sk-... docker compose up --build
```
- Frontend: http://localhost:3000
- Backend:  http://localhost:8082

The frontend waits for the backend healthcheck (`/api/v1/health`) before starting and reaches it over the compose network via `BACKEND_URL=http://backend:8082`.

## Tests
```bash
mvn test
```
- `SummaryResponseValidatorTest` — schema validation: markdown-fenced / prose-wrapped JSON extraction, invalid JSON, bad sentiment enum, missing/blank fields, keyword count bounds, non-string keywords.
- `OpenAIServiceTest` — retry-on-hallucination (invalid → valid on retry), retry exhaustion, cache hits for identical requests, and distinct cache keys per `maxLength`.

## Prompt engineering
The few-shot template (`summarization_prompt.st`) teaches the model the exact JSON shape with two labeled examples and hard rules (JSON only, sentiment enum, 3–5 keywords). Combined with server-side schema validation and retries, this keeps outputs structured even when the model drifts.
