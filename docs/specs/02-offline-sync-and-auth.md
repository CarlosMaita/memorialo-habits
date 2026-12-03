# 02 — Autenticación por Correo y Protocolo de Sincronización Offline-First

> [!IMPORTANT]
> **Alcance de Autenticación MVP:** Se descarta **Google Sign-In / OAuth social** de momento. La aplicación funciona **100% local sin cuenta obligatoria** desde el primer segundo, y ofrece **Registro e Inicio de Sesión únicamente por Correo Electrónico y Contraseña** para respaldar y sincronizar datos con el servidor.

---

## 1. Flujo de Autenticación por Correo y Contraseña

### 1.1 Requisitos de Seguridad
- **Hashing de contraseñas:** `Argon2id` (`memoryCost: 65536` [64 MB], `timeCost: 3`, `parallelism: 4`).
- **Validación de entrada (Zod):**
  - `email`: normalizado a minúsculas + `trim()`, formato RFC 5322 válido, longitud máx. 254.
  - `password`: mínimo 8 caracteres, máximo 128 caracteres.
  - `preferredLocale`: enum obligatorio en el registro inicial `'en' | 'es' | 'pt'` (*al registrarse por primera vez en la app se pregunta explícitamente al usuario en qué idioma usará Memorialo: English, Español o Português*).
- **Tokens:**
  - `accessToken`: JWT firmado (`HS256` con secreto de 256 bits o `EdDSA`), expiración corta de **15 minutos**, payload `{ sub: userId, isPro: boolean, locale: 'en' | 'es' | 'pt', iat, exp }`.
  - `refreshToken`: Token opaco criptográfico de 32 bytes aleatorios (`base64url`), expiración de **30 días** con **rotación en cada uso** (`POST /api/v1/auth/refresh`). En PostgreSQL solo se almacena `SHA-256(refreshToken)`. Si se detecta reutilización de un token ya rotado, se revoca toda la familia de sesiones del dispositivo.
- **Almacenamiento en Android:** `DataStore` cifrado mediante clave maestra en `AndroidKeyStore` (`AES256_GCM`).
- **Rate Limiting (Fastify `@fastify/rate-limit`):** Máximo 5 intentos fallidos por IP/email cada 15 minutos en `/login`, `/register` y `/forgot-password`.

### 1.2 Endpoints de Autenticación y Preferencia de Idioma (`/api/v1/auth/*` y `/users/me`)

| Método y Ruta | Request Body | Respuesta `200 / 201` | Notas |
| :--- | :--- | :--- | :--- |
| `POST /api/v1/auth/register` | `{ email, password, displayName, preferredLocale, timezone, deviceId }` | `{ user, accessToken, refreshToken }` | Exige `preferredLocale` (`'en' \| 'es' \| 'pt'`) elegido en la pantalla de registro y habilita fusión del perfil local |
| `POST /api/v1/auth/login` | `{ email, password, deviceId, deviceName }` | `{ user, accessToken, refreshToken }` | Devuelve `user.preferredLocale` para aplicar el idioma guardado de la cuenta en el dispositivo |
| `PATCH /api/v1/users/me/locale` | `{ preferredLocale }` | `{ ok: true, preferredLocale }` | Permite cambiar posteriormente entre Inglés (`en`), Español (`es`) y Portugués (`pt`) desde Ajustes |
| `POST /api/v1/auth/refresh` | `{ refreshToken, deviceId }` | `{ accessToken, refreshToken }` | Rota el `refreshToken` anterior |
| `POST /api/v1/auth/logout` | `{ refreshToken }` | `{ ok: true }` | Revoca sesión en servidor; en Android conserva u ofrece limpiar caché local |
| `POST /api/v1/auth/forgot-password` | `{ email }` | `{ ok: true }` | Respuesta constante anti-enumeración; envía correo en el `preferred_locale` del usuario (`en`, `es` o `pt`) |
| `POST /api/v1/auth/reset-password` | `{ email, code, newPassword }` | `{ ok: true }` | Actualiza hash `Argon2id` e invalida sesiones previas |

---

## 2. Transición Transparente: Modo Offline Anónimo -> Cuenta en Servidor

1. **Arranque en Frío sin Internet:**
   - Al instalar **Memorialo**, el usuario entra directo al dashboard o creador de su primer hábito **sin muro de registro**.
   - Se genera `local_device_id` (UUIDv4) y todos los hábitos/registros usan IDs **UUIDv7** ordenables temporalmente con `user_id = NULL`.
   - Cada cambio local inserta su evento correspondiente en `sync_outbox`.
2. **Vinculación al Registrarse o Iniciar Sesión por Correo:**
   - Cuando el usuario crea su cuenta (ej. desde Ajustes o desde el banner *"Respalda tu racha en la nube"*), la app asigna `user_id = user.id` a todas las filas locales donde `user_id IS NULL`.
   - Inmediatamente encola un trabajo prioritario `OneTimeWorkRequest` de sincronización:
     1. **Push** de toda la cola `sync_outbox` acumulada offline (hábitos, logs diarios, sesiones de cronómetro).
     2. **Pull** desde `since_version = 0` por si el usuario ya tenía datos previos en esa cuenta desde otro teléfono Android.

---

## 3. Protocolo Delta Sync Bidireccional (`Push` + `Pull`)

```mermaid
sequenceDiagram
    participant UI as UI / Cronómetro (Android)
    participant Room as Room SQLite + sync_outbox
    participant WM as WorkManager SyncWorker
    participant API as Fastify Sync Engine
    participant PG as PostgreSQL

    UI->>Room: Guarda hábito / check-in / sesión timer (Transacción Local <5ms)
    Room->>WM: Encola SyncWorker (Constraint: CONNECTED)
    Note over UI,Room: Si NO hay internet, la app sigue 100% operativa
    WM->>API: POST /api/v1/sync/push (batch <= 100 mutaciones con mutationId)
    API->>PG: Verifica sync_processed_mutations + aplica LWW / Append-Only
    PG-->>API: Nuevos server_version + ackedMutationIds
    API-->>WM: 200 OK { ackedMutationIds, currentServerVersion }
    WM->>Room: Borra ackedMutationIds de sync_outbox
    WM->>API: GET /api/v1/sync/pull?sinceVersion=last_pull_server_version
    API->>PG: SELECT cambios WHERE server_version > sinceVersion LIMIT 500
    PG-->>API: Delta de habits, logs, timer_sessions, entitlements
    API-->>WM: 200 OK { changes, nextVersion, hasMore }
    WM->>Room: Upsert transaccional local + actualiza last_pull_server_version
```

### 3.1 Contrato `POST /api/v1/sync/push`
```json
{
  "deviceId": "01938e2a-4c11-7b00-91ab-001122334455",
  "mutations": [
    {
      "mutationId": "01938e30-1000-7a12-8b01-aa11bb22cc33",
      "entityType": "HABIT",
      "entityId": "01938e2f-9900-7d10-9f00-112233445566",
      "operation": "UPSERT",
      "clientUpdatedAt": "2026-12-03T20:15:00.000Z",
      "payload": {
        "desire": "Ser un Sr. Developer",
        "title": "Estudiar todos los días sobre programación",
        "intensityType": "TIME",
        "targetIntensity": 7200,
        "intensityUnit": "hr",
        "frequencyType": "DAILY",
        "frequencyValue": 127,
        "isArchived": false
      }
    },
    {
      "mutationId": "01938e55-2200-7c44-9a11-dd44ee55ff66",
      "entityType": "TIMER_SESSION",
      "entityId": "01938e55-2100-7b11-8c22-77889900aabb",
      "operation": "INSERT",
      "clientUpdatedAt": "2026-12-03T22:15:00.000Z",
      "payload": {
        "habitId": "01938e2f-9900-7d10-9f00-112233445566",
        "logDate": "2026-12-03",
        "startedAt": "2026-12-03T20:15:00.000Z",
        "endedAt": "2026-12-03T22:15:00.000Z",
        "durationSeconds": 7200
      }
    }
  ]
}
```

### 3.2 Estrategia Determinista de Resolución de Conflictos
1. **Idempotencia estricta:** Si `mutationId` ya existe en `sync_processed_mutations`, el servidor lo incluye en `ackedMutationIds` sin re-ejecutar efectos secundarios.
2. **Protección contra reloj adelantado:** El servidor acota `effective_updated_at = LEAST(clientUpdatedAt, NOW() + INTERVAL '5 minutes')`.
3. **Hábitos (`HABIT`):** *Last-Write-Wins (LWW)* comparando `effective_updated_at >= habits.client_updated_at`. Borrados son *soft-deletes* (`deleted_at`) para propagarse a otros dispositivos.
4. **Sesiones de Cronómetro (`TIMER_SESSION`):** *Append-Only* por `entityId` (UUIDv7). Al insertar una nueva sesión para `(habit_id, log_date)`, el servidor recalcula `habit_daily_logs.logged_intensity = GREATEST(logged_intensity, COALESCE(SUM(duration_seconds), 0) + manual_delta_seconds)` y actualiza `intensity_level`, `consolidated_days_count` y `current_streak`.
5. **Logs Diarios por Cantidad (`DAILY_LOG`):** Si dos dispositivos reportan progreso el mismo `log_date` offline, gana el registro con `effective_updated_at` más reciente (o `GREATEST` cuando la operación es `INCREMENT_INTENSITY`).
