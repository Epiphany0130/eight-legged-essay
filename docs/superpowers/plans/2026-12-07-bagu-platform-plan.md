# 八股文刷题平台 Implementation Plan

> **For agentic workers:** Implementing inline task-by-task with strict TDD + SDD, pushing to GitHub and deploying to `https://richardgu.xyz/eightleggedessay/`.

**Goal:** Build and deploy a full-stack multi-user + admin interview Q&A ("八股文") practice platform with Typora PDF text+image parsing, voice/text mock Q&A with Xiaomi MiMo analysis, Socratic SSE AI tutor, mastery tagging, and subpath deployment under `https://richardgu.xyz/eightleggedessay/`.

**Architecture:** Monorepo with `backend/` (Java 21 + Spring Boot 3.4 + MyBatis-Plus + Flyway + MySQL 8.0 + Apache PDFBox) running on `127.0.0.1:8086`, `frontend/` (React 19 + TypeScript + Vite + Tailwind CSS, `base: '/eightleggedessay/'`), and `deploy/` (Nginx subpath snippet + systemd service + deploy script). All secrets live in `.env` files outside git.

**Tech Stack:** Java 21, Spring Boot 3.4, Spring Security (JWT + BCrypt salted hashing), MyBatis-Plus, Flyway, MySQL 8.0, Apache PDFBox 3.x, H2 (test), JUnit 5 + MockMvc, React 19, TypeScript, Vite, Tailwind CSS, Vitest + React Testing Library.

**Spec:** `docs/superpowers/specs/2026-12-07-bagu-platform-design.md`

## Global Constraints
- Subpath deployment: `https://richardgu.xyz/eightleggedessay/` (frontend base `/eightleggedessay/`, API `/eightleggedessay/api/`, images `/eightleggedessay/uploads/images/`).
- Salted password hashing: `BCryptPasswordEncoder` (unique per-password salt) verified in unit tests.
- Strict AI isolation: only `/api/questions/{id}/evaluate` and `/api/questions/{id}/tutor/chat` invoke MiMo (`mimo-v2.6-flash`) and count against rate/daily limits; all non-AI features work 100% when AI quota is exhausted.
- Public registration requires invite code (`REGISTER_INVITE_CODE`).
- Never commit secrets or the 94MB PDFs to git.

## Review Focus
1. **Salted password hashing**: registering two users with identical passwords produces different stored hashes, and login verifies correctly while rejecting wrong passwords.
2. **Invite code & RBAC**: registration without/wrong invite code returns 400; `USER` hitting `/api/admin/**` returns 403.
3. **Strict AI isolation**: when daily global AI cap is hit, `/evaluate` and `/tutor/chat` return 429 with friendly message while `/questions`, `/questions/next`, `/mastery`, and PDF parsing still return 200.
4. **PDF parsing with Kangxi radicals & images**: NFKC normalization converts `⼩林` -> `小林`, extracts embedded images to `ImageStorageService` at right order, and cleans up orphan images when a draft is discarded.
5. **Spoiler-free UX**: selecting a question or drawing a random question hides the answer until the user clicks "查看解析".

---

### Task 1: Backend Scaffold, Flyway Schema, Salted Auth & RBAC (TDD)
- Files: `backend/pom.xml`, `backend/src/main/resources/application.yml`, `backend/src/main/resources/db/migration/V1__init.sql`, `backend/src/main/java/com/bagu/**` (config, security, auth, user, common).
- Tests: `AuthServiceTest`, `AuthControllerTest` (BCrypt unique salt verification, invite code validation, JWT auth, `ROLE_ADMIN` guard returning 403 for `USER`).

### Task 2: Category, Question Bank, Random/Sequential Draw & Mastery Tagging (TDD)
- Files: `category/`, `question/`, `progress/` controllers, services, mappers, entities, DTOs.
- Tests: `QuestionServiceTest`, `QuestionControllerTest` (category/mastery filtering, sequential & random next draw avoiding current question, mastery tag updates per user isolation, admin CRUD).

### Task 3: PDF Parser with Coordinate-Ordered Image Extraction & Async Drafts (TDD)
- Files: `storage/ImageStorageService.java`, `storage/LocalImageStorageService.java`, `pdf/PdfParserService.java`, `pdf/PdfImportService.java`, `pdf/AdminPdfController.java`.
- Tests: `PdfParserServiceTest` (NFKC normalization, heading/question splitting, embedded image extraction + markdown interleaving, orphan image cleanup on discard/confirm) + real-file smoke test against `Java 面试题.pdf` & `MySQL+Redis 面试题.pdf`.

### Task 4: Xiaomi MiMo Client, AI Rate Limiter, Evaluation & SSE Guided Tutor (TDD)
- Files: `ai/AiRateLimiter.java`, `ai/MimoClient.java`, `ai/PracticeEvaluationService.java`, `ai/TutorChatService.java`, `ai/AiPracticeController.java`.
- Tests: `AiRateLimiterTest` (per-user minute/day + global daily cap), `PracticeEvaluationServiceTest` (mocked MiMo JSON parsing, answer truncation, attempt persistence), `TutorChatServiceTest` (bounded 10-message sliding window, SSE streaming, reset session), `AiIsolationTest` (non-AI endpoints unaffected when cap is 0).

### Task 5: React Frontend (Mobile-Responsive, Spoiler-Free, Voice STT + Admin Portal) (TDD)
- Files: `frontend/vite.config.ts` (`base: '/eightleggedessay/'`), `frontend/src/api/`, `frontend/src/pages/` (`LoginPage`, `RegisterPage`, `StudyPage` with left list + right spoiler-free panel, `RandomDrawPage`, `AdminImportPage`, `AdminQuestionsPage`), `frontend/src/components/` (`VoiceAnswerPanel`, `AiEvaluationCard`, `AiTutorPanel`, `MarkdownAnswer`, `MasteryBar`).
- Tests: Vitest + RTL covering spoiler-free toggle ("查看解析"), voice input + fallback notice, random draw page, mastery tagging, admin PDF preview edit & confirm.

### Task 6: Server Setup, Nginx Subpath, Deploy Script, Git Push & Live PDF Import
- Files: `deploy/eightleggedessay.nginx.conf`, `deploy/eightleggedessay.service`, `deploy/deploy.sh`.
- Actions: Create MySQL DB `eight_legged_essay`, configure `/etc/nginx/snippets/eightleggedessay.conf` + include in `personal-site`, build & deploy JAR + frontend dist, import both Xiaolin PDFs via Admin API, push all code to GitHub, run full live E2E verification.
