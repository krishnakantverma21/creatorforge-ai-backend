# CreatorForge AI — Backend Starter

Java 21 · Spring Boot 4 · MySQL · Spring Security · JWT

This is the initial backend foundation. It includes registration, login, JWT-protected profile and credit-balance endpoints, basic project CRUD (create/list/read), Flyway schema migration, and Swagger UI. AI provider integrations, payment processing, refresh-token rotation, email verification, and production-grade credit charging are intentionally scheduled for later milestones.

## Requirements
- JDK 21
- Maven 3.6.3+ (Maven 3.9.x recommended)
- MySQL 8.x
- Git (optional)

Spring Boot 4 requires Java 17+; Java 21 is supported. Boot 4 uses the newer `spring-boot-starter-webmvc` starter rather than the deprecated `spring-boot-starter-web`.

## 1. Create the database
```sql
CREATE DATABASE creatorforge CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```
Flyway creates the tables on first startup.

## 2. Configure environment
Copy `.env.example` to `.env` for your own reference, then export the variables in your terminal or configure them in your IDE Run Configuration. Spring Boot does not automatically load `.env` files.

Windows PowerShell example:
```powershell
$env:DB_URL="jdbc:mysql://localhost:3306/creatorforge?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_mysql_password"
$env:JWT_SECRET="replace-this-with-a-random-secret-of-at-least-32-bytes"
$env:APP_CORS_ORIGINS="http://localhost:5173,http://localhost:3000"
```

For local development, the application has fallback values in `application.yml`. Change the JWT secret and database password before sharing or deploying. Never commit real secrets.

## 3. Run the backend
```bash
mvn clean spring-boot:run
```
Or package it:
```bash
mvn clean package
java -jar target/creatorforge-api-0.1.0-SNAPSHOT.jar
```

Base URL: `http://localhost:8080`
Swagger UI: `http://localhost:8080/swagger-ui.html`
Health: `http://localhost:8080/actuator/health`
API details: [`docs/API.md`](docs/API.md)

## 4. Test registration (PowerShell)
```powershell
$body = @{ email="creator@example.com"; password="StrongPass123"; displayName="Creator" } | ConvertTo-Json
$auth = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/auth/register -ContentType "application/json" -Body $body
$token = $auth.accessToken
Invoke-RestMethod -Uri http://localhost:8080/api/v1/users/me -Headers @{ Authorization = "Bearer $token" }
Invoke-RestMethod -Uri http://localhost:8080/api/v1/credits/balance -Headers @{ Authorization = "Bearer $token" }
```

## Project layout
```text
creatorforge-ai-backend/
├── src/main/java/com/creatorforge/
│   ├── auth/          # registration and login
│   ├── config/        # security, CORS, OpenAPI
│   ├── common/        # shared API error handling
│   ├── credits/       # wallet and transaction foundation
│   ├── project/       # saved creator projects
│   ├── security/      # JWT service and filter
│   └── user/          # user entity, repository, profile API
├── src/main/resources/
│   ├── application.yml
│   └── db/migration/  # Flyway SQL migrations
├── docs/API.md
├── pom.xml
└── README.md
```

## Database tables
- `users`: identity, email, password hash, role, status
- `credit_wallets`: current balance and optimistic-lock version
- `credit_transactions`: immutable credit ledger entries
- `projects`: saved scripts, thumbnail prompts and other creator projects

## Security notes before production
- The included JWT access token is a first development implementation. Add refresh-token rotation, revocation, email verification, password reset, account lockout and stronger abuse controls before public launch.
- Use HTTPS, managed secrets, strict CORS origins, upload validation, API rate limits and payment webhook signature checks.
- Do not trust a client-supplied credit amount. All credit changes must be calculated and recorded server-side in a database transaction.
- Do not store generated media as local server files; use private object storage and expiring signed URLs.
- The included welcome credits are a starter feature, not yet a complete billing/credit-consumption system.

## 5. AI Script Generator (OpenAI Responses API)

The first AI feature is `POST /api/v1/ai/scripts/generate`. It requires a JWT Bearer token and an OpenAI API key configured on the backend. The endpoint charges `SCRIPT_GENERATION_COST` credits (default 10), saves the generated script as a project of type `AI_SCRIPT`, and returns the remaining balance. If the provider call or save fails, the reserved credits are refunded and a ledger entry is recorded.

Set the API key in the same Windows CMD window used to start Maven:

```cmd
set "OPENAI_API_KEY=your-real-api-key"
set "OPENAI_MODEL=gpt-6.2-astra"
set "SCRIPT_GENERATION_COST=10"
mvn spring-boot:run
```

Do not commit the API key, place it in React/Flutter code, or share it in screenshots. OpenAI API usage is billed separately by OpenAI; CreatorForge credits are an application-level balance and are not OpenAI credits.

Example authenticated request:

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

Supported platforms: `YOUTUBE_SHORTS`, `YOUTUBE_LONG`, `INSTAGRAM_REEL`. Duration must be 15–600 seconds. The request accepts `topic`, `platform`, `durationSeconds`, `language`, `tone`, and optional `targetAudience` and `keyPoints`.

A successful response uses HTTP `201 Created` and includes `projectId`, `title`, `platform`, `script`, `creditsCharged`, `creditsRemaining`, and `createdAt`. Generated scripts are also available through the user's existing project list/detail endpoints.

The model is configurable through `OPENAI_MODEL`; the default is `gpt-6.2-astra` as shown in the current OpenAI API quickstart. See https://developers.openai.com/api/docs/quickstart and https://developers.openai.com/api/reference/resources/responses/methods/create.
