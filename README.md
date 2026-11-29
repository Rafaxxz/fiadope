# FiadoPe API (backend)

API REST de FiadoPe con Spring Boot 3, Spring Security (JWT + MFA), PostgreSQL y Flyway.

## Local

```bash
./mvnw spring-boot:run
```

Swagger: `http://localhost:8080/swagger-ui.html`

## Render

1. New -> Web Service (Docker) o Blueprint, rama `backend`, region Oregon.
2. Completar las variables marcadas sin valor:
   - `DB_PASSWORD`: la clave de fiadope-db (no se sube al repo)
   - `CORS_ORIGINS`: URL del frontend
   - `MAIL_*`: SMTP (opcional, sin SMTP el codigo MFA solo sale en el log)
3. Health check: `/actuator/health`.

Flyway crea las tablas en el primer arranque. Poner `SEED_ENABLED=false` si no se quieren los datos de demo.
