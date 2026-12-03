# 01 — Modelo de Dominio y Base de Datos (Memorialo)

## 1. Filosofía del Producto: Los 4 Pilares del Hábito Base

En **Memorialo**, un hábito nunca es una tarea aislada: conecta una **motivación identitaria** con una **acción medible en intensidad y tiempo**. Todo hábito posee obligatoriamente cuatro atributos base:

| Pilar | Campo Técnico | Descripción | Ejemplo Canónico |
| :--- | :--- | :--- | :--- |
| **1. Deseo / Motivación** | `desire` | La meta identitaria o razón profunda detrás del esfuerzo | *"Ser un Sr. Developer"* |
| **2. Hábito (Actividad)** | `title` | La acción recurrente concreta que construye ese deseo | *"Estudiar todos los días sobre programación"* |
| **3. Intensidad** | `intensity_type` + `target_intensity` + `intensity_unit` | Cuánto tiempo (con cronómetro) o cuánta cantidad exige una sesión completa | `TIME`, `7200` seg (`2 hr`) |
| **4. Frecuencia** | `frequency_type` + `frequency_value` | Con qué cadencia debe ejecutarse | `DAILY` (`127` bitmask L-D) |

---

## 2. Reglas de Intensidad y Escala del Mapa Tipo GitHub (21d -> 365d)

### 2.1 Cálculo del Nivel de Intensidad Diario (`intensity_level` 0..4)
Cada registro diario guarda `target_snapshot` (la meta vigente ese día) para que futuros cambios de meta no alteren el pasado. Sea `ratio = logged_intensity / target_snapshot`:

- **Nivel `0` (`0%`):** Sin actividad registrada (`logged_intensity == 0` y `status != 'FROZEN'`). Color gris neutro base.
- **Nivel `1` (`1% – 39%`):** Inicio mínimo (ej. 20 min de 2 hr). Verde suave nivel 1.
- **Nivel `2` (`40% – 69%`):** Esfuerzo medio (ej. 1 hr de 2 hr). Verde medio nivel 2.
- **Nivel `3` (`70% – 99%`):** Casi completo (ej. 1 hr 40 min de 2 hr). Verde intenso nivel 3.
- **Nivel `4` (`>= 100%`):** Meta diaria alcanzada o superada (`status = 'COMPLETED'`). Verde esmeralda brillante nivel 4.
- **Estado Especial `FROZEN`:** Día protegido por un **Congelador de Racha**. Se pinta en azul hielo con micro-icono de cristal; **mantiene viva la racha (`current_streak`)**, pero no suma como día efectivo de consolidación de los 21 días.

### 2.2 Consolidación de los Primeros 21 Días -> Vista Anual 365 Días
1. **Etapa de Consolidación (Días efectivos `0..20`):**
   - El hábito muestra como protagonista el **Mapa de Consolidación de 21 Días** (matriz `3 filas × 7 columnas` numerada `Día 1` .. `Día 21`).
   - Un día cuenta para avanzar el contador `consolidated_days_count` cuando `intensity_level >= 1` (o según configuración estricta `intensity_level == 4`; por defecto en MVP: `logged_intensity >= 0.5 * target_snapshot` cuenta como día válido de consolidación y `>= 1.0 * target_snapshot` otorga sello perfecto, garantizando motivación sin premiar toques vacíos de 1 segundo).
2. **Hito Día 21 y Transición a Vista GitHub Completa:**
   - Al alcanzar `consolidated_days_count == 21`, se persiste `consolidated_at = NOW()` y se dispara animación de celebración.
   - A partir del día 22, la pantalla del hábito desbloquea el **Heatmap Histórico Anual estilo GitHub (52 semanas × 7 días)** desplazable horizontalmente, manteniendo un **contorno dorado/destacado** sobre las primeras 3 semanas (los 21 días fundacionales) e insignia *"Hábito Consolidado (21d)"*.

---

## 3. Reglas de Rachas (`Streaks`) y Zonas Horarias

1. **Fechas Locales Puras (`YYYY-MM-DD`):** Todos los check-ins se indexan por la fecha calendario local del dispositivo (`log_date`), nunca truncando `UTC`. Si el usuario estudia a las `23:45` hora local, cuenta para hoy en su zona horaria.
2. **Días No Programados:**
   - `DAILY`: `frequency_value = 127` (`0b1111111`, Lunes=bit 0 .. Domingo=bit 6). Todos los días son exigibles.
   - `SPECIFIC_DAYS`: bitmask de 7 bits (ej. Lunes a Viernes = `0b0011111 = 31`). Los días con bit `0` son descanso: no rompen la racha si no hay registro, y si el usuario registra actividad extra, suma intensidad total y pinta el heatmap.
   - `TIMES_PER_WEEK`: `frequency_value` entre `1` y `6` (ej. `3` veces por semana). La racha no se rompe mientras queden suficientes días restantes en la semana ISO (Lunes-Domingo) para alcanzar la cuota semanal.
3. **Condición de Día Cumplido para Racha:** Un día programado mantiene e incrementa `current_streak` en `+1` si `logged_intensity >= target_snapshot` (`status = 'COMPLETED'`), o mantiene `current_streak` sin incrementar si `status = 'FROZEN'`.

---

## 4. Esquema Relacional Servidor (PostgreSQL 16 / Neon Postgres)

El archivo ejecutable de referencia se encuentra en `sql/postgres_schema.sql`. Tablas principales:

- `users`: Cuenta autenticada exclusivamente por **Correo y Contraseña (`Argon2id`)** en MVP (`id`, `email`, `password_hash`, `display_name`, `preferred_locale` [`'en' | 'es' | 'pt'`], `timezone`, `is_pro`, `pro_expires_at`, `pro_monthly_freezes_remaining`, `extra_habit_credits`, `created_at`, `updated_at`). *Nota: Sin columnas obligatorias de Google OAuth en MVP.*
- `auth_sessions`: Sesiones de `Refresh Token` rotativos (`id`, `user_id`, `refresh_token_hash`, `device_id`, `device_name`, `expires_at`, `revoked_at`).
- `password_reset_tokens`: Códigos/tokens temporales de recuperación por correo (`id`, `user_id`, `token_hash`, `expires_at`, `used_at`), enviados en el `preferred_locale` del usuario (`en`, `es` o `pt`).
- `habits`: Los 4 pilares + progreso de 21 días + rachas + cursores de sincronización (`server_version`, `client_updated_at`, `deleted_at`).
- `habit_daily_logs`: Registro agregado por `(habit_id, log_date)` con `logged_intensity`, `target_snapshot`, `intensity_level`, `status`, `unlock_source`.
- `habit_timer_sessions`: Sesiones individuales del cronómetro (`id`, `habit_id`, `user_id`, `log_date`, `started_at`, `ended_at`, `duration_seconds`, `client_updated_at`, `server_version`). Diseño *append-only* idempotente para evitar pérdida de tiempo en sincronizaciones concurrentes.
- `streak_freeze_events`: Historial auditable de congelamientos aplicados (`id`, `user_id`, `habit_id`, `frozen_date`, `funding_source`: `'REWARDED_AD' | 'PRO_QUOTA'`).
- `reward_ad_grants`: Tokens de recompensa otorgados por ver videos de AdMob (`id`, `user_id`, `device_id`, `action_type`, `admob_transaction_id`, `consumed_at`, `expires_at`).
- `subscriptions`: Estado de Google Play Billing (`id`, `user_id`, `product_id`, `base_plan_id`, `purchase_token`, `status`, `current_period_end`, `auto_renewing`).
- `sync_processed_mutations`: Registro de `mutation_id` procesados para garantizar **idempotencia exacta** ante reintentos de red en `POST /api/v1/sync/push`.

---

## 5. Esquema Local Offline-First en Android (Room / SQLite)

El archivo ejecutable de referencia se encuentra en `sql/room_sqlite_schema.sql`. Incluye espejo local de `habits`, `habit_daily_logs`, `habit_timer_sessions`, `streak_freeze_events` más tres tablas exclusivas del motor local:

1. `local_app_state` (singleton `id = 1`): Guarda `local_device_id`, `logged_in_user_id` (`NULL` si opera 100% offline sin cuenta), `preferred_locale` (`'en' | 'es' | 'pt'`), `locale_confirmed_on_register`, `last_pull_server_version`, `is_pro_cached`, `pro_entitlement_until_ms`, `week_edit_unlocked_until_ms`, `extra_habit_credits`.
2. `active_timer_state` (singleton o 1 por hábito activo): Persiste `habit_id`, `started_wall_clock_ms`, `started_elapsed_realtime_ms`, `accumulated_seconds_before_pause`, `state` (`'RUNNING' | 'PAUSED'`) para sobrevivir bloqueos de pantalla y muerte del proceso por el sistema operativo.
3. `sync_outbox`: Cola FIFO persistente (`mutation_id`, `entity_type`, `entity_id`, `operation`, `payload_json`, `created_at_ms`, `retry_count`, `last_error`) consumida por `WorkManager`.

---

## 6. Consultas de Estadísticas del Hábito

La pantalla **Estadísticas del Hábito** calcula en local (directamente sobre Room en `< 5 ms`, sin depender de internet):

1. **Resumen de Identidad:** `"Has invertido 48.5 horas en: Ser un Sr. Developer"`.
2. **Progreso de Consolidación:** `min(consolidated_days_count, 21) / 21` + fecha de consolidación si ya se logró.
3. **Rachas:** `current_streak` vs `best_streak` + congeladores usados en el mes.
4. **Tasa de Cumplimiento (30d y Global):** `(días con status = 'COMPLETED') / (días programados transcurridos) * 100`.
5. **Intensidad Media por Sesión y Distribución por Día de la Semana (`L..D`):** Qué días de la semana el usuario alcanza mayor intensidad promedio.
6. **Tendencia de las últimas 8 semanas:** Suma de intensidad semanal comparada contra la meta semanal (`target_intensity * días_programados_semana`).
