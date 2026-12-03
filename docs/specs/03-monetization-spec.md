# 03 — Monetización Híbrida: Videos Recompensados (AdMob) y Suscripción Memorialo Pro

## 1. Resumen del Modelo de Negocio

**Memorialo** combina un onboarding gratuito libre de fricción inicial con **Videos Recompensados (Rewarded Video Ads)** en acciones estratégicas de alto valor percibido y una **Suscripción Pro económica** para eliminar toda la publicidad y desbloquear uso ilimitado.

| Capacidad | Plan Gratis (Con Videos Clave) | Memorialo Pro (\$2.99/mes o Anual -30%) |
| :--- | :--- | :--- |
| **Crear Hábitos Activos** | **Primeros 2 hábitos gratis**; del **3er hábito en adelante** requiere ver 1 Video Recompensado por hábito creado | **Ilimitados** sin anuncios |
| **Check-in del Día Actual + Cronómetro** | Gratis y sin anuncios interruptivos | Gratis y sin anuncios |
| **Habilitar Registros de la Semana** *(editar días pasados de los últimos 7 días)* | Requiere ver **1 Video Recompensado** (abre ventana de edición de 15 min) | **Siempre habilitado** (semanal e histórico) |
| **Congelar Racha (`Streak Freeze`)** | Requiere ver **1 Video Recompensado** al activar el congelador (máx. 2 por semana por hábito) | **Incluye 4 congeladores automáticos/mes** + uso sin anuncios |
| **Publicidad en la App** | Videos recompensados en las 3 acciones clave | **0% Publicidad** en toda la app |

---

## 2. Especificación Oficial de Precios de Suscripción (Google Play Billing v7)

- **Producto de Suscripción en Google Play Console:** `memorialo_pro`
- **Planes Base (`basePlanId`):**
  1. **Mensual (`pro-monthly`):**
     - Precio oficial: **\$2.99 USD / mes** (Google Play convierte automáticamente a moneda local según país).
  2. **Anual con Promoción ~30% OFF (`pro-yearly-30off`):**
     - Precio oficial confirmado: **\$24.99 USD / año** (frente a \$35.88 USD pagando mes a mes — equivale a **\$2.08 USD / mes**, etiquetado en UI en los 3 idiomas como **"Ahorra 30%" / "Save 30%" / "Economize 30%"**).

---

## 3. Reglas Exactas de los 3 Gateways de Video Recompensado (AdMob)

### Acción Clave 1: Crear un Hábito Nuevo (`CREATE_EXTRA_HABIT`)
1. El caso de uso `CanCreateHabitUseCase` consulta en Room:
   ```sql
   SELECT COUNT(*) FROM habits WHERE deleted_at IS NULL AND is_archived = 0;
   ```
2. Si `isPro == true` **o** `activeCount < 2` **o** `extra_habit_credits > 0`:
   - Permite guardar el hábito inmediatamente (si usó `extra_habit_credits`, decrementa en `1` dentro de la misma transacción Room).
3. Si `activeCount >= 2` y `isPro == false`:
   - Muestra un BottomSheet claro antes de finalizar:
     - **Opción Primaria:** *"Ver un video corto para crear este hábito gratis"* -> lanza `RewardedAd` de AdMob. Al dispararse `OnUserEarnedRewardListener`, incrementa `extra_habit_credits += 1` y guarda el hábito automáticamente.
     - **Opción Secundaria:** *"Pasar a Memorialo Pro (\$2.99/mes o -30% anual) — Hábitos ilimitados y sin publicidad"*.

### Acción Clave 2: Habilitar Registros de la Semana (`UNLOCK_WEEK_LOGS`)
1. En el calendario/tarjeta semanal, tocar **Hoy (`LocalDate.now()`)** siempre permite registrar intensidad o abrir el cronómetro gratis.
2. Si un usuario gratuito toca cualquier fecha entre `LocalDate.now().minusDays(6)` y `LocalDate.now().minusDays(1)`:
   - Verifica si `local_app_state.week_edit_unlocked_until > System.currentTimeMillis()`.
   - Si NO está desbloqueado, muestra modal *"¿Olvidaste anotar un día de esta semana?"*:
     - Al completar el Video Recompensado, establece `week_edit_unlocked_until = now + 15 minutos` y etiqueta los logs modificados con `unlock_source = 'REWARDED_AD_WEEK'`.
   - Fechas anteriores a `now - 6 días` muestran CTA exclusivo hacia **Memorialo Pro** (para incentivar constancia semanal y conversión a suscripción).

### Acción Clave 3: Congelar Racha (`FREEZE_STREAK`)
1. Escenarios donde aparece el botón **Congelar Racha**:
   - **Preventivo (Hoy):** El usuario sabe que hoy no podrá cumplir (viaje, enfermedad) y congela el día actual.
   - **Rescate (Ayer):** Ayer fue día programado, quedó sin cumplir (`MISSED`) y el usuario tenía `current_streak >= 2`. Durante todo el día siguiente puede rescatar su racha congelando `yesterday`.
2. Si `isPro == true` y tiene `pro_freezes_remaining > 0`: aplica el congelamiento al instante sin anuncios.
3. Si `isPro == false`: reproduce el Video Recompensado; al completarse (`onUserEarnedReward`), inserta `streak_freeze_events` (`funding_source = 'REWARDED_AD'`), marca `habit_daily_logs.status = 'FROZEN'` y recalcula/restaura `current_streak`.

---

## 4. Verificación Server-Side y Comportamiento Offline

### 4.1 Verificación de Suscripciones (Google Play Billing + Backend)
1. **En Android:** `BillingClient` (v7.x) ejecuta `launchBillingFlow` y al recibir `PurchaseState.PURCHASED`:
   - Envía `POST /api/v1/monetization/verify-subscription` con `{ purchaseToken, productId, basePlanId }`.
   - El servidor consulta `purchases.subscriptionsv2.get` de Google Play Developer API, llama `acknowledge` si aún no está confirmada, actualiza `users.is_pro = true` y `users.pro_expires_at`, y devuelve un `entitlementJwt` firmado.
2. **Webhook RTDN:** `POST /api/v1/webhooks/google-play` procesa renovaciones, cancelaciones, periodos de gracia (`SUBSCRIPTION_IN_GRACE_PERIOD`) y expiraciones en segundo plano.
3. **Soporte Offline para Usuarios Pro:** Room cachea `pro_entitlement_until` más la respuesta local de `BillingClient.queryPurchasesAsync()` de Google Play Store en el dispositivo, permitiendo que el suscriptor Pro use toda la app en modo avión sin ver jamás un bloqueo publicitario.

### 4.2 Verificación Antifraude de AdMob (SSV)
- Cada solicitud de `RewardedAd` configura `ServerSideVerificationOptions` con `userId` (o `deviceId`) y `customData = JSON({ actionType, nonce })`.
- Cuando hay cuenta vinculada, Google AdMob invoca `GET /api/v1/monetization/admob-ssv`, donde Fastify verifica la firma ECDSA con las claves públicas oficiales de AdMob y registra el crédito en `reward_ad_grants`.
- Para no degradar UX si el callback SSV tarda unos segundos, el cliente Android otorga la recompensa localmente al recibir `OnUserEarnedRewardListener` y adjunta el `admob_nonce` en la mutación del `sync_outbox`.
