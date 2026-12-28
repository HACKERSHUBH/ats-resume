# ATS Resume Pro

Spring Boot 3 (Java 17) + Angular 21 app to:
- **Score** a resume (PDF/DOCX/TXT/pasted) against a job description (hard skills, keywords, title, sections, contact, impact, action verbs, length, readability).
- **Tailor** a resume to a job description (headline, skills ordering, confirmed missing skills, summary rewrite, stronger bullets, relevance ordering; optional AI rewrite).
- **Build** an ATS-friendly single-column resume from scratch with live preview and PDF/DOCX export.
  - Drag-and-drop sections, roles, projects, education, certifications, awards, bullets (between roles) and skills (between categories).
  - Awards (title, organization, optional date, description) and Projects (name, optional date, description).
  - Add custom sections from templates (Volunteer Experience, Publications, Leadership & Activities, Languages, Training & Courses, Custom); headings and entries are editable and the sections can be reordered or deleted.
  - Skill categories (bold heading + inline skills, or stacked) with adjustable space above/below headings.
  - Layout controls: ATS-safe font, size, margins, line/paragraph/section spacing, alignment, presets, page-break preview.
  - Imports keep the original section order, skill categories and dominant font/size.
  - Autocorrect: LanguageTool (`PROOFREAD_URL`, default public API) plus offline rules; tech terms are protected.

## Structure
```
backend/   Spring Boot API  (/api/**)
frontend/  Angular SPA
Dockerfile single container: Angular is built and served by Spring Boot
render.yaml  Render.com blueprint (free plan)
```

## API
| Method | Path | Body |
|---|---|---|
| POST | /api/ats/score | `{resumeText \| resume, jobDescription}` |
| POST | /api/ats/score-file | multipart `file`, `jobDescription` |
| POST | /api/ats/tailor | `{resumeText \| resume, jobDescription, confirmedSkills[], targetTitle?}` |
| POST | /api/resume/parse | multipart `file` |
| POST | /api/resume/parse-text | `{text}` |
| POST | /api/resume/export/pdf \| docx | Resume JSON |
| POST | /api/resume/proofread | Resume JSON -> corrections |
| GET | /api/info | AI status |

## Run locally
```bash
# backend (http://localhost:8080)
cd backend && mvn spring-boot:run

# frontend (http://localhost:4200, proxies /api to 8080)
cd frontend && npm install && npm start
```
Tests: `cd backend && mvn test`

Single jar (like production):
```bash
cd frontend && npx ng build
cp -r dist/frontend/browser/. ../backend/src/main/resources/static/
cd ../backend && mvn package -DskipTests && java -jar target/ats-resume.jar
```

## Optional AI rewriting (free)
Rule-based tailoring works without any key. For AI-written summaries/bullets, set an OpenAI-compatible key:
- Google Gemini (free tier): create a key at https://aistudio.google.com/apikey and set `AI_API_KEY`.
  Defaults: `AI_BASE_URL=https://generativelanguage.googleapis.com/v1beta/openai`, `AI_MODEL=gemini-2.0-flash`.
- Groq (free tier) alternative: `AI_BASE_URL=https://api.groq.com/openai/v1`, `AI_MODEL=llama-3.3-70b-versatile`.

The AI is instructed never to add employers, numbers or skills that are not already in the resume.

## Free hosting

### Option A - Render (recommended, free `*.onrender.com` HTTPS domain)
1. Push this folder to a GitHub repository.
2. Go to https://dashboard.render.com -> **New** -> **Blueprint** -> select the repo (uses `render.yaml`).
3. Optionally set `AI_API_KEY` when prompted.
4. App is live at `https://ats-resume-pro.onrender.com` (name may differ if taken).

Free instances sleep after ~15 min idle; the first request then takes ~30-60s.

### Option B - Koyeb (free `*.koyeb.app` domain)
**Create Web Service** -> GitHub -> builder **Dockerfile** -> port `8080` -> health check `/actuator/health`.

### Option C - Split hosting
- Backend: Render/Koyeb as above, set `CORS_ALLOWED_ORIGINS=https://<your-frontend-domain>`.
- Frontend: set `apiUrl` in `frontend/src/environments/environment.ts` to `https://<backend>/api`, then deploy `frontend/dist/frontend/browser` to Netlify, Vercel, Cloudflare Pages or GitHub Pages (all free). Add a SPA rewrite of `/*` to `/index.html`.

### Custom domain
All of the above support attaching a custom domain for free (you only pay for the domain itself).
