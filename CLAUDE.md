# CLAUDE.md — Reglas del proyecto Blossom Commerce

Prueba técnica con backend en Java (Spring Boot) en `backend/` y frontend en React + TypeScript (Vite) en `frontend/`.

## Ramas

- Solo existen **dos ramas**: `main` y `develop`.
- **Todo el trabajo se hace en `develop`.**
- No crear ramas de features, fixes, `feat/*`, `fix/*` ni ninguna otra, ni locales ni remotas.
- `main` solo recibe cambios desde `develop`.

## Commits

- No añadir colaboradores ni líneas `Co-Authored-By` (ni de Claude ni de nadie) en los mensajes de commit.
- Mensajes en formato convencional: `feat: ...`, `fix: ...`, `chore: ...`, `docs: ...`.

## Orden inicial

1. Commit `feat: init frontend scaffold` con la carpeta `frontend/`.
2. Commit `feat: init backend scaffold` con la carpeta `backend/`.
Ambos commits van en `develop`.

## Estructura

```
blossom-commerce/
├── CLAUDE.md
├── README.md
├── frontend/   # React + TypeScript + Vite
└── backend/    # Java 21 + Spring Boot + Maven
```

## Ejecución

- Frontend: `cd frontend && npm install && npm run dev` (http://localhost:5173)
- Backend: `cd backend && mvn spring-boot:run` (http://localhost:8080)
