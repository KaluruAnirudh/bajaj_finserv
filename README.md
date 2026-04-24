# Quiz Leaderboard System

This is a small full-stack app for the Vidal quiz task. The Spring Boot backend handles the slow polling workflow and score aggregation, while the React frontend gives that workflow a simple operator-friendly screen instead of making you watch terminal logs for a minute.

## Project structure

`backend/`
Spring Boot API with polling, deduplication, aggregation, submit forwarding, and exception handling.

`frontend/`
React + Vite client with a simple fetch/submit workflow and a table view for the final ranking.

## Backend setup

1. Make sure Java 17+ and Maven are installed.
2. Set your registration number as an environment variable.

```powershell
$env:REG_NO="YOUR_REGISTRATION_NUMBER"
```

3. Start the Spring Boot app.

```powershell
cd backend
mvn spring-boot:run
```

The backend runs on `http://localhost:8080` and exposes:

- `GET /api/leaderboard`
- `POST /api/submit`

## Frontend setup

1. Make sure Node.js 18+ is installed.
2. Install dependencies and start the Vite dev server.

```powershell
cd frontend
npm install
npm run dev
```

The frontend runs on `http://localhost:5173`.

If you need a different backend URL, create `frontend/.env` from `frontend/.env.example`.

## How the leaderboard is built

The external feed is polled 10 times. There is a hard 5-second sleep between polls, so a full fetch is intentionally slow and usually takes about 50 seconds end to end.

Each event is deduplicated using:

```text
roundId + "_" + participant
```

- A `HashSet` stores event keys that have already been seen.
- A `HashMap<String, Integer>` keeps the running score per participant.
- Duplicate entries are skipped and logged with their event key.
- The final list is sorted by score descending, then by participant name for stable ordering.

This matters because the upstream API can repeat the same round entry across polls. Without deduplication, the leaderboard would inflate scores every time the same event reappeared.

## Sample response

```json
{
  "leaderboard": [
    { "participant": "Alice", "totalScore": 100 },
    { "participant": "Bob", "totalScore": 70 },
    { "participant": "Charlie", "totalScore": 50 }
  ],
  "totalScore": 220
}
```

## Notes

- `POST /api/submit` accepts the leaderboard payload from the frontend and forwards it to the validator API.
- If the frontend does not send a body, the backend falls back to the most recently fetched leaderboard.
- The backend logs poll numbers, event counts, and duplicate keys to make debugging easier.
- The frontend shows a live loading state during the long polling window so the UI does not look frozen.
