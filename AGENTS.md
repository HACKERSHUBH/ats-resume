# AGENTS.md

- JAVA_HOME on this machine is misconfigured; run Maven with `JAVA_HOME="C:\Program Files\Java\jdk-17.0.21.1"`.
- Backend tests: `cd backend && mvn test`
- Frontend build: `cd frontend && npx ng build` (Angular 21, zoneless, standalone components, signals)
- Dev: backend `mvn spring-boot:run` (8080) + frontend `npm start` (4200, proxies /api).
- Production: root `Dockerfile` builds Angular into `backend/src/main/resources/static` and runs one Spring Boot jar; deployed via `render.yaml`.
