# RegressAI — a regression/ANOVA engine with an agentic AI layer

A Spring Boot service that fits simple and multiple linear regression models,
builds ANOVA tables, runs residual diagnostics (leverage, Cook's distance,
studentized residuals), and performs forward-selection / backward-elimination
variable selection on uploaded CSV data — then exposes all of that to an LLM
**agent** that can actually call these tools on its own, rather than just
chatting about statistics in the abstract.

Built as an interview portfolio project: it's meant to demonstrate (1) real
statistical implementation, not a library call, and (2) genuine tool-calling
agent design with Spring AI, not a thin ChatGPT wrapper.

## Why this exists

Most "AI project" portfolios are a CRUD app with a chatbot bolted on. This
does the opposite: the domain logic (OLS via matrix algebra, ANOVA, t/F
significance tests, leverage/Cook's distance, forward/backward selection with
partial F-tests) is implemented from the statistical definitions in
`com.regressai.core` — zero Spring dependency, fully unit tested — and then
wrapped so an LLM can *use* it: inspect a dataset, decide which columns to
regress, run variable selection, and explain the result, all via multi-step
tool calls it chooses to make.

## Architecture

```
com.regressai
├── core       stat engine: SimpleLinearRegression, MultipleLinearRegression
│              (OLS via (X'X)⁻¹X'Y), AnovaTable, Diagnostics, VariableSelection.
│              Plain Java + Apache Commons Math. No Spring here on purpose —
│              it's the part that has to be provably correct, so it's the
│              part that's cheapest to unit test in isolation.
│
├── dataset    CsvParser + DatasetService/Repository (JPA + H2). Uploaded CSVs
│              are stored as raw text and re-parsed on read; numeric columns
│              are detected automatically (every value in the column parses
│              as a double).
│
├── web        REST controllers over dataset + core: upload, list, fit model,
│              forward/backward selection. Thin — just wiring HTTP to core.
│
├── agent      Spring AI ChatClient + @Tool-annotated methods
│              (RegressionTools) that wrap the exact same DatasetService /
│              MultipleLinearRegression / VariableSelection calls the REST
│              controllers use. The model decides which tool(s) to call and
│              in what order — that's the "agentic" part.
│
└── resources/static   a small vanilla HTML/JS page: upload a CSV, fit a
                        model or run selection, or just chat with the agent.
```

## Running it

Prerequisites: JDK 21+, Maven (or use your IDE's Maven integration).

```bash
cp .env.example .env
# edit .env and paste in a real OPENAI_API_KEY
mvn spring-boot:run
```

Then open **http://localhost:8080**. Without a real API key everything works
*except* the chat panel (`/api/agent/chat`) — dataset upload, model fitting,
and forward/backward selection don't touch the LLM at all.

Run the test suite (no API key needed — the context-load test uses a dummy
key that's never actually called):

```bash
mvn test
```

## API

| Method | Path | What it does |
|---|---|---|
| `POST` | `/api/datasets` | Upload a CSV (`multipart/form-data`, fields `file`, optional `name`) |
| `GET` | `/api/datasets` | List uploaded datasets |
| `GET` | `/api/datasets/{id}` | Dataset summary + column names + preview rows |
| `POST` | `/api/datasets/{id}/models` | Fit a model: `{ "response": "Y", "predictors": ["X1","X2"] }` |
| `POST` | `/api/datasets/{id}/models/forward-selection` | `{ "response": "Y", "candidates": [...], "alpha": 0.05 }` |
| `POST` | `/api/datasets/{id}/models/backward-elimination` | Same shape as forward selection |
| `POST` | `/api/agent/chat` | `{ "message": "..." }` → the agent's reply, after however many tool calls it decides to make |

A single predictor and multiple predictors hit the **same** `/models`
endpoint — simple regression is just the k=1 case of multiple regression
(and there's a unit test proving the matrix solver agrees with the
closed-form simple-regression formulas to within floating-point error).

## How the agent actually works

`AgentConfig` builds one `ChatClient` with a system prompt and
`RegressionTools` registered via `.defaultTools(...)`. Every public method in
`RegressionTools` annotated `@Tool` becomes a function the model can choose
to call, with the JSON schema generated from the method signature and
`@ToolParam` descriptions. A typical exchange:

1. User asks: *"Which variables actually predict blood pressure in dataset 3?"*
2. Model calls `getDatasetColumns(3)` to see what's available.
3. Model calls `runForwardSelection(3, "bp", [...candidates], null)`.
4. Model reads the step trace (ESS, partial F, p-value at each step) and
   writes a plain-English summary — it never invents numbers, because every
   number it reports came out of a tool call.

Two non-obvious things worth knowing if you extend this:

- **Tool method return types must be concrete, not `Object`.** Spring AI's
  scanner filters out any `@Tool` method whose return type is assignable to
  `Function`/`Supplier`/`Consumer` (so it doesn't confuse them with the
  *other* way to register a tool, as a `@Bean` returning a lambda) — and
  `Object` satisfies that assignability check too, since everything is
  assignable to `Object`. First version of this used `Object` return types
  to unify "success" and "error" results and Spring AI silently dropped
  every tool at startup with `No @Tool annotated methods found`.
- **You don't need to catch exceptions inside a tool method.** Spring AI's
  default `ToolExecutionExceptionProcessor` already catches whatever a tool
  throws and feeds the exception message back to the model as the tool
  result, instead of failing the whole chat request. `DatasetService`'s
  exceptions already have model-friendly messages (e.g. *"'foo' is not a
  numeric column. Numeric columns are: [...]"*), so the agent can read that
  and retry with a corrected column name on its own.

## Testing philosophy

`SimpleLinearRegressionTest` checks the engine against numbers verified by
hand from an ST3006 (Regression Analysis) lecture dataset — plastic hardness
vs. hours since molding — down to the coefficients, the ANOVA F-statistic,
and confidence/prediction intervals. `MultipleLinearRegressionTest` then
cross-checks the general matrix solver against that same simple-regression
result (k=1 must agree exactly) and recovers exact coefficients from a
synthetic, noise-free multi-predictor dataset. `VariableSelectionTest` uses a
deterministic (non-random) synthetic dataset with one real predictor and one
irrelevant one, to check forward/backward selection actually keep the real
one and drop the noise. `RegressAiApplicationTests` is a pure Spring context
smoke test — it would have caught the `@Tool`/`Object` bug above at build
time instead of at first manual run.

## How I used AI tools

- Used Claude Code to scaffold the Spring Boot project, generate boilerplate and draft unit tests.
- Wrote and verified the core statistics myself (OLS, ANOVA, diagnostics), checking outputs against manual calculations.
- Rejected or rewrote AI suggestions that were numerically wrong or overcomplicated.

## Talking points for an interview

- Why simple regression is implemented separately from the matrix solver
  (easier to hand-verify, and it's a genuine cross-check test rather than
  redundant code).
- The `Object`-return-type bug above — a real debugging story with a root
  cause, not just "I got it working."
- Why exceptions are allowed to propagate out of `@Tool` methods instead of
  being caught locally (framework already handles it — don't build what you
  don't need).
- **Two more bugs only live end-to-end testing caught** (both fixed, both
  worth walking through in an interview because neither showed up in unit
  tests or in `mvn test`'s Spring context smoke test):
  - `Dataset.columnNames`/`numericColumnNames` are `@ElementCollection`s,
    lazy by default. Creating a dataset and immediately reading it back
    worked fine (same Hibernate session, same JVM), which is exactly the
    path a quick manual test takes — but `GET /api/datasets` on a *freshly
    started* app (entity genuinely reloaded from disk) threw
    `LazyInitializationException` during JSON serialization, because
    serialization happens after the transactional session that loaded the
    entity has already closed. Fixed by marking those two collections
    `fetch = FetchType.EAGER` — the right call here since they're a handful
    of short strings, not something worth the complexity of manual
    transaction/DTO-materialization management.
  - Uncaught provider errors (bad key, no quota, rate limits) surfaced as a
    raw 500 with a stack trace instead of a usable API response. Added
    handlers for Spring AI's `NonTransientAiException` /
    `TransientAiException` so the API always returns a clean `{"error": "..."}`
    with an appropriate status code — confirmed live against a real
    `insufficient_quota` response from OpenAI.
- Backward elimination vs. forward selection vs. stepwise, and why neither
  is "correct" — they're both greedy heuristics over the same partial-F test
  and can disagree on real, collinear data.
- Multicollinearity: a full-model F-test can be significant while every
  individual t-test is not, precisely because standard errors inflate when
  predictors are correlated.
- Where this would need to change for production: streaming chat responses,
  auth on the dataset endpoints, moving off H2, rate-limiting the `/agent`
  endpoint, and probably a Bonferroni-style correction if the app ever
  surfaces the individual per-coefficient t-tests as a formal decision
  rather than exploratory output.

## Possible extensions

- Dummy/indicator variables and interaction terms for categorical columns
  (the core module currently only accepts numeric columns).
- Mallows' Cp-based best-subsets search (the `VariableSelection.cp(...)`
  helper is already there; nothing calls it yet).
- Server-sent events / streaming for the chat endpoint.
- A proper frontend framework instead of the single static HTML/JS page.
