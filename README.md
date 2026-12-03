# Live Quiz Arena

Host a live classroom quiz with 6-digit PIN & QR joining, timed questions driven by a server `TaskScheduler`, real-time leaderboard, dedicated Projector & Player views, PDF/Topic draft generation + validation, session reconnect restoration, Admin console, and CSV report export.

## Core Capabilities

- **Roles**: `ROLE_HOST`, `ROLE_PLAYER` (plus guest PIN/QR play), `ROLE_ADMIN`
- **Quiz Authoring (`POST /api/quizzes`)**: Supports **MCQ**, **True/False**, **Text Answer**, and **Poll** questions.
- **Draft Generation & Validation**: Generate draft questions from a **topic** or **uploaded PDF** (Apache PDFBox + optional OpenAI/Gemini LLM integration) and validate them (`POST /api/quizzes/validate`) before publishing/hosting.
- **Server-Driven Phases & Deadlines**: Spring `TaskScheduler` drives `LOBBY -> QUESTION_ACTIVE -> QUESTION_REVEAL -> LEADERBOARD -> ENDED` with authoritative server clocks.
- **One Answer Per Player Per Question**: Enforced at both database (`UNIQUE` constraint) and `ScoringService` layers.
- **Projector View & Separate Player View**:
  - Projector View: `/projector/:pin`
  - Host Control Panel: `/host/games/:gameId`
  - Player Join & Play View: `/join/:pin` -> `/play/:pin`
- **Reconnect Restoration**: Mid-round refresh/reconnect restores exact active question, server countdown, locked submission, score, and rank (`POST /api/games/{pin}/reconnect`, `GET /api/games/{id}/state`).
- **CSV Report Export**: `GET /api/games/{id}/report.csv` downloads full participant standings, accuracy, response times, and per-question answers.

## Local Run (Zero Docker Required)

Uses embedded H2 file database (`./backend/data/quizarena`) and Spring's built-in STOMP WebSocket broker—no Docker, PostgreSQL, Redis, or MinIO needed!

### 1. Start Backend (`http://localhost:8081`)
```bash
cd backend
.\mvnw.cmd spring-boot:run
```

### 2. Start Frontend (`http://localhost:5173`)
```bash
cd frontend
npm install
npm run dev
```

### Demo Accounts (Password: `demo123`)
- **Host**: `host@quizarena.local`
- **Player**: `player@quizarena.local`
- **Admin**: `admin@quizarena.local`

## Team Branch Split (4 Conflict-Free Branches)
See [TEAM_BRANCHES.md](TEAM_BRANCHES.md) for the exact 4-member ownership breakdown.
