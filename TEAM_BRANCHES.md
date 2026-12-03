# Live Quiz Arena — 4-Member Conflict-Free Branch Architecture

This repository is organized into **1 shared stable core** (`base-core`) and **4 completely disjoint feature modules** so 4 team members can work on 4 separate GitHub branches and merge into `main` with **zero merge conflicts**.

## Branch Ownership Matrix

| Member | Branch Name | Owned Backend Package(s) | Owned Frontend Directory | Key Responsibilities |
| :--- | :--- | :--- | :--- | :--- |
| **Member 1** | `member1-quiz-authoring` | `backend/src/main/java/com/quizlive/authoring/**` | `frontend/src/features/authoring/**` | Auth, Quiz CRUD (MCQ, True/False, Text Answer, Poll), PDFBox + Topic/LLM Draft Generation, Quiz Validation |
| **Member 2** | `member2-game-engine` | `backend/src/main/java/com/quizlive/game/**` | `frontend/src/features/game/**` | `GameSession`, `Participant`, `Answer`, `TaskScheduler` Server Phases & Deadlines, STOMP `/app/games/{id}/answer`, Scoring, PIN/QR, Reconnect API |
| **Member 3** | `member3-host-projector` | *(Uses Member 2 APIs)* | `frontend/src/features/projector/**` | Host Live Control Panel (`/host/games/:gameId`) & Classroom Projector View (`/projector/:pin`) |
| **Member 4** | `member4-player-reports-admin` | `backend/src/main/java/com/quizlive/report/**`<br>`backend/src/main/java/com/quizlive/admin/**` | `frontend/src/features/player/**`<br>`frontend/src/features/report/**`<br>`frontend/src/features/admin/**`<br>`frontend/src/features/member4Routes.tsx` | Separate Player View (`/join`, `/play/:pin`), Mid-Round Reconnect Restore, CSV Report Export (`GET /api/games/{id}/report.csv`), Admin Console (`/admin/dashboard`) |

## Why Zero Conflicts Are Guaranteed

1. **Disjoint Java Packages**: No two members share any entity, repository, service, or controller file. Spring Security uses `@EnableMethodSecurity` + `@PreAuthorize` on each member's own controllers instead of editing a shared `SecurityConfig`.
2. **Disjoint Frontend Feature Folders**: Each member exports a route array (`authoringRoutes`, `projectorRoutes`, `member4Routes`) that `src/App.tsx` composes in `base-core`.
3. **Shared Core (`base-core`)**: Contains `pom.xml`, `application.yml`, `com.quizlive.core.*`, `frontend/package.json`, `frontend/src/shared/*`, and `src/App.tsx`.

## How to Push 4 Branches to GitHub Cleanly

Each local branch already exists in Git branched cleanly from `base-core` and merged into `main`:

```bash
git remote add origin <YOUR_GITHUB_REPO_URL>
git push -u origin main
git push -u origin member1-quiz-authoring
git push -u origin member2-game-engine
git push -u origin member3-host-projector
git push -u origin member4-player-reports-admin
```
