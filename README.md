# 🛡️ Secure Mail & URL Analyzer

🇹🇷 [Türkçe oku](README.tr.md)

[![CI](https://github.com/Berat8777/secure-mail-analyzer/actions/workflows/ci.yml/badge.svg)](https://github.com/Berat8777/secure-mail-analyzer/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4-6DB33F?logo=springboot)
![Angular](https://img.shields.io/badge/Angular-22-DD0031?logo=angular)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15-336791?logo=postgresql)

A web application that checks emails and URLs for signs of phishing. The text is sent to Google Gemini, and a small rule engine looks at it at the same time. If Gemini cannot be reached, the result comes from the rules alone and the screen says so.

This is a learning project. A "LOW" result means nothing suspicious was found, not that the content is safe.

> The interface is in Turkish.

## Screens

### Sign in
<img width="700" alt="Login screen" src="docs/images/login.png" />

Users sign in with an email address and password, or create an account on the same screen. Each user can only see their own analyses.

### Email analysis
<img width="700" alt="Email analysis screen" src="docs/images/email-analysis.png" />

### URL analysis
<img width="700" alt="URL analysis screen" src="docs/images/url-analysis.png" />

### History
<img width="700" alt="Analysis history screen" src="docs/images/history.png" />

### Admin dashboard
<img width="700" alt="Admin dashboard" src="docs/images/admin-dashboard.png" />

Shows the total number of analyses, how many were high, medium or low risk, and the most common threat types.

## How an analysis works

```mermaid
flowchart LR
  B[Browser] --> N[nginx + Angular]
  N -->|"/api"| S[Spring Boot]
  S --> R[Rule engine]
  S --> G[Google Gemini]
  S --> P[(PostgreSQL)]
```

1. **The rules** look for:
   * brand names in addresses that do not belong to the brand, including lookalikes such as `g00gle.com`
   * plain HTTP links, IP addresses, link shorteners, hidden hosts (`user@host`) and domain endings that are common in phishing
   * requests for passwords, ID numbers or card details, threats to close an account, and pressure to act quickly (Turkish and English)
2. **Gemini** reads the same text and returns a risk level, the reasons and the threat types in a fixed JSON format. The analysed text is passed as data, separate from the instructions. An answer that does not fit the format is rejected.
3. If the rules say HIGH and Gemini says LOW, the result becomes MEDIUM, so a message that talks the model into a "safe" answer still raises a warning.
4. If Gemini does not answer, the result of the rules is used and marked as such.

## Run with Docker

```bash
git clone https://github.com/Berat8777/secure-mail-analyzer.git
cd secure-mail-analyzer
cp .env.example .env   # set DB_PASSWORD, and GEMINI_API_KEY if you have one
docker compose up --build -d
```

Open http://localhost:4200 and create an account. The API is also available on http://localhost:8080 and the database on port 5432, both only from your own machine.

| Variable | Purpose |
|---|---|
| `DB_PASSWORD` | Database password, required |
| `GEMINI_API_KEY` | Gemini key. Without it only the rules are used |
| `GEMINI_MODEL` | Gemini model, optional |
| `DEMO_USERS_ENABLED`, `DEMO_USER_PASSWORD` | Creates `test@analyzer.example` and `admin@analyzer.example` with the password you choose. Off by default, for local testing only |

To make one of your own accounts an administrator:

```bash
docker compose exec postgres psql -U postgres -d mail_analyzer \
  -c "UPDATE users SET role = 'ADMIN' WHERE email = 'you@example.com';"
```

> **Upgrading an old installation:** earlier versions created accounts with the password `123456`, including an administrator. They stay in your database until you delete them or change their password. Check with `SELECT id, email, role FROM users;`.

## Develop

You need Java 21, Maven, Node.js 22 and PostgreSQL (`docker compose up -d postgres`).

```bash
# API on http://localhost:8080
cd backend
SPRING_DATASOURCE_PASSWORD=... GEMINI_API_KEY=... mvn spring-boot:run

# Interface on http://localhost:4200, /api is forwarded to port 8080
cd frontend
npm ci
npm start
```

Tests: `mvn verify` in `backend` (needs PostgreSQL), `npx ng test --watch=false` in `frontend`. Both run on every push.

## Kubernetes

The files in `k8s/` are meant for Minikube or Docker Desktop and use images built on your machine:

```bash
# Minikube only: build inside its Docker
eval $(minikube docker-env)

docker build -t secure-mail-analyzer-backend:latest backend
docker build -t secure-mail-analyzer-frontend:latest frontend

cp k8s/secret.yaml.example k8s/secret.yaml   # put your own values in it, git ignores this file
kubectl apply -f k8s/
```

The interface is on port 30080 of the node.

## Before putting it on the internet

* Serve it over HTTPS and set `SESSION_COOKIE_SECURE=true` on the backend.
* If another proxy sits in front of nginx, every visitor shares that proxy's address for the login and sign-up limits. Set nginx's `real_ip` settings for it.
* Analysed text is stored in the database as it is and sent to Google. Tell your users.
* Sessions and request limits are kept in memory, so they reset on restart and only work with one backend instance.

## Documentation

* [API](docs/api-documentation.md) (Turkish)
* [Database schema](docs/database-schema.md) (Turkish)

## Ideas for later

* Attachment analysis
* VirusTotal, WHOIS and DNS lookups
* PDF reports
* Support for other language models

---

**Ali Berat Algün**
