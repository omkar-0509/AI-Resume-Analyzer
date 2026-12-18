# Known Issues & Environment Notes — AI Resume Analyzer

1. **Live `LIVE_GEMINI` External Call Not Yet Executed**
   - `GEMINI_API_KEY` is not set in the current environment, so while `GeminiAnalysisService` is verified via `MockRestServiceServer` unit tests (header auth, `gemini-3.8-flash` endpoint, `models/` prefix normalization, structured JSON parsing, `404`/`429`/`401`/malformed JSON handling), an actual live request against Google's `gemini-3.8-flash` endpoint still needs to be tested with the user's `GEMINI_API_KEY`.

2. **Backend Process Currently Stopped After Host Restart**
   - `http://localhost:8080/api/health` is currently unreachable (`HTTP_STATUS:000`) following the earlier server restart; the user needs to start `mvn -f backend/pom.xml spring-boot:run` with `DB_PASSWORD` (and optional `GEMINI_API_KEY`) exported.

3. **Vite Dev Server Sandbox Restriction**
   - Running `npm run dev` inside the restricted command sandbox triggers `EPERM` errors in `browserslist` (`stat '/Users/omkarshewale/package.json'`) and blocks `/api` proxying to `localhost:8080`. Run Vite outside the sandbox (`BypassSandbox: true` or directly in a local terminal).

4. **Hibernate Test Dialect Info Warning**
   - `backend/src/test/resources/application-test.yml` explicitly sets `database-platform: org.hibernate.dialect.MySQLDialect` for H2 `MODE=MySQL`, which logs a harmless Hibernate deprecation warning (`HHH90000025`); all 13 backend tests pass cleanly.
