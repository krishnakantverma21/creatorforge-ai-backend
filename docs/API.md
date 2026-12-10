# CreatorForge AI API

Base URL: `http://localhost:8080`

All endpoints except registration, login, health and Swagger documentation require `Authorization: Bearer <accessToken>`.

## Authentication
- `POST /api/v1/auth/register`
- `POST /api/v1/auth/login`

## User and credits
- `GET /api/v1/users/me`
- `GET /api/v1/credits/balance`

## Projects
- `GET /api/v1/projects`
- `POST /api/v1/projects`
- `GET /api/v1/projects/{id}`

## AI Script Generator
`POST /api/v1/ai/scripts/generate` (JWT required)

Request body:
```json
{
  "topic": "5 underrated anime you should watch",
  "platform": "YOUTUBE_SHORTS",
  "durationSeconds": 45,
  "language": "English",
  "tone": "Energetic and engaging",
  "targetAudience": "Anime fans aged 16-30",
  "keyPoints": "Use a strong hook, avoid spoilers, end with a question"
}
```

Allowed `platform`: `YOUTUBE_SHORTS`, `YOUTUBE_LONG`, `INSTAGRAM_REEL`. `durationSeconds` must be 15–600. The endpoint charges the configured generation cost (default 10 credits) and stores the generated script as an `AI_SCRIPT` project. A failed generation is refunded.

Success: `201 Created`
```json
{
  "projectId": "uuid",
  "title": "5 underrated anime you should watch",
  "platform": "YOUTUBE_SHORTS",
  "script": "...",
  "creditsCharged": 10,
  "creditsRemaining": 90,
  "createdAt": "2026-11-29T00:00:00Z"
}
```

Errors: `400` invalid request, `402` insufficient credits, `502` AI provider error, `503` missing OpenAI API key.
