# FiadoPe API (backend)

API REST de FiadoPe con Spring Boot 3, Spring Security (JWT + MFA), PostgreSQL y Flyway.

## Local

```bash
./mvnw spring-boot:run
```

Swagger: `http://localhost:8080/swagger-ui.html`

## Render

1. New -> Blueprint, elegir este repo y la rama `backend` (usa `render.yaml`).
2. Completar las variables marcadas sin valor:
   - `DB_URL`: `jdbc:postgresql://<host interno de fiadope-db>:5432/fiadope` (Render da la URL como `postgresql://...`, hay que pasarla a formato JDBC)
   - `CORS_ORIGINS`: URL del frontend
   - `MAIL_*`: SMTP (opcional, sin SMTP el codigo MFA solo sale en el log)
3. Health check: `/actuator/health`.

Flyway crea las tablas en el primer arranque. Poner `SEED_ENABLED=false` si no se quieren los datos de demo.
