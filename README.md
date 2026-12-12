# Blossom Commerce

Technical assessment: an online flower shop with a **Java (Spring Boot) backend** and a
**React (Vite + TypeScript) frontend**.

## Structure

```
blossom-commerce/
├── docker-compose.yml   # PostgreSQL + backend
├── .env.example         # Environment variables (copy to .env)
├── frontend/            # React + TypeScript + Vite
└── backend/             # Java 21 + Spring Boot + Maven
```

## Quick start (Docker)

```bash
cp .env.example .env        # set POSTGRES_PASSWORD, JWT_SECRET and ADMIN_PASSWORD (and POSTGRES_PORT if 5432 is taken)
docker compose up --build
```

- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html

See each folder's README for details. The backend can also run without Docker on an in-memory database;
see [backend/README.md](backend/README.md).
