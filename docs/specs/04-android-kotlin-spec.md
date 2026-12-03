# 04 — Arquitectura Android Nativa Ligera y Multilenguaje (Kotlin + Jetpack Compose)

## 1. Principios de Ingeniería: Ligereza, Rapidez, Offline-First e Internacionalización

1. **Tamaño Objetivo de Descarga:** **< 12 MB en Google Play** (`.aab` con R8 Full Mode, `isMinifyEnabled = true`, `isShrinkResources = true`, iconos 100% `VectorDrawable`, sin librerías pesadas de gráficas ni Google Sign-In SDK).
2. **Soporte Nativo Trilingüe (`en`, `es`, `pt`):**
   - Toda la interfaz, notificaciones del cronómetro, formatos de unidades y pantallas de estadísticas están completamente traducidas a **Inglés (`en`)**, **Español (`es`)** y **Portugués (`pt`)**.
   - En `app/build.gradle.kts`, restringir `androidResources { localeFilters += listOf("en", "es", "pt") }` para empaquetar **únicamente** esos 3 idiomas y eliminar cadenas innecesarias de librerías AndroidX/Material, reduciendo varios megabytes del APK.
3. **Arranque en Frío (`Cold Start`):** **< 350 ms** en gama media Android. Toda la pantalla principal lee un `Flow<List<HabitCardUiModel>>` directo desde **Room (SQLite con WAL activado)** sin esperar llamadas HTTP.
4. **Cero Reflexión en Runtime:** Compilación con **KSP** y `kotlinx.serialization` para JSON.
5. **Min SDK / Target SDK:** `minSdk = 26` (Android 8.0+), `targetSdk = 35`.

---

## 2. Estructura de Paquetes y Recursos (`com.memorialo.app`)

```text
android-app/
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml          # Declara android:localeConfig="@xml/locales_config"
│       ├── res/
│       │   ├── xml/locales_config.xml   # <locale android:name="en"/>, "es", "pt"
│       │   ├── values/strings.xml       # Inglés (en - base fallback)
│       │   ├── values-es/strings.xml    # Español (es)
│       │   └── values-pt/strings.xml    # Português (pt)
│       └── kotlin/com/memorialo/app/
│           ├── MemorialoApp.kt
│           ├── MainActivity.kt          # AppCompatActivity / Per-App Locale support
│           ├── core/
│           │   ├── database/            # RoomDatabase, DAOs, Entities, TypeConverters
│           │   ├── datastore/           # Encrypted TokenStore & LocalePreferences
│           │   ├── i18n/                # AppLocaleManager (en / es / pt instant switch)
│           │   ├── network/             # OkHttp + kotlinx.serialization + Accept-Language header
│           │   ├── sync/                # OutboxManager + SyncWorker (WorkManager)
│           │   └── time/                # ClockProvider & ElapsedRealtimeProvider
│           ├── domain/
│           │   ├── model/               # Habit, DailyLog, SupportedLocale(EN, ES, PT), HabitStats
│           │   └── usecase/             # CreateHabit, LogIntensity, SetAppLocaleUseCase...
│           ├── feature/
│           │   ├── home/                # Lista diaria + Check-in rápido + tira semanal
│           │   ├── habit_editor/        # Wizard 4 Pilares (Deseo -> Hábito -> Intensidad -> Frecuencia)
│           │   ├── habit_detail/        # Mapa 21d -> Heatmap GitHub 365d + Historial
│           │   ├── timer/               # HabitTimerForegroundService + Pantalla Cronómetro Focus
│           │   ├── stats/               # Estadísticas del Hábito (Canvas Charts propios)
│           │   ├── auth/                # Registro (con selector obligatorio EN/ES/PT) / Login Correo
│           │   ├── settings/            # Cambio de idioma (EN/ES/PT), cuenta y sincronización
│           │   └── monetization/        # AdMobRewardedManager + PlayBilling ($2.99 / $24.99)
│           └── ui/
│               ├── theme/               # Material 3 Palette (Esmeralda Consolidación)
│               └── components/          # Consolidation21Grid, GitHubYearCanvas, LanguagePicker
└── gradle/libs.versions.toml
```

---

## 3. Flujo de Idioma en la App (`English`, `Español`, `Português`)

1. **Antes de Registrarse (Uso Offline Anónimo):**
   - La app detecta el idioma del sistema Android: si es `es*` inicia en `es`, si es `pt*` inicia en `pt`, y para cualquier otro idioma inicia en `en`. El usuario también puede cambiarlo desde un icono rápido o Ajustes.
2. **Al Registrarse por Primera Vez (`RegisterScreen`):**
   - **Requisito obligatorio de UX y Dominio:** En el formulario de creación de cuenta por correo se incluye el selector explícito **"¿En qué idioma usarás Memorialo? / Choose your app language / Escolha o idioma do app"** con 3 opciones claras:
     - `English (en)`
     - `Español (es)`
     - `Português (pt)`
   - Al confirmar el registro:
     1. `AppLocaleManager` invoca `AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))` actualizando toda la app al instante.
     2. Guarda `preferred_locale = code` y `locale_confirmed_on_register = 1` en `local_app_state` (Room).
     3. Envía `preferredLocale` en `POST /api/v1/auth/register` para persistirlo en `users.preferred_locale`.
3. **Al Iniciar Sesión en Otro Dispositivo (`LoginScreen`):**
   - Al recibir `user.preferredLocale` del servidor, `AppLocaleManager` aplica automáticamente el idioma preferido de la cuenta del usuario.

---

## 4. Especificación de Pantallas y Componentes Críticos

### 4.1 Creador de Hábitos Nuevos (Los 4 Pilares)
1. **Deseo o Motivación (`desire`):** Ejemplos localizados (*EN: "Become a Sr. Developer"*, *ES: "Ser un Sr. Developer"*, *PT: "Tornar-me um Sr. Developer"*).
2. **Hábito (`title`):** Actividad concreta recurrente.
3. **Intensidad (`intensityType` + `targetIntensity` + `unit`):**
   - **Por Tiempo** (habilita automáticamente el **Cronómetro**, guardado en segundos) vs **Por Cantidad** (valor entero + unidad).
4. **Frecuencia (`frequencyType`):** **Diariamente** (`DAILY`), **Días específicos** (`SPECIFIC_DAYS`) o **Veces por semana** (`TIMES_PER_WEEK`).
5. **Validación de Monetización al Guardar:** Primeros 2 hábitos activos gratis; del 3ro en adelante solicita **Video Recompensado** o **Memorialo Pro**.

### 4.2 Registro Diario de Intensidad (`Check-in`) y Cronómetro (`HabitTimerForegroundService`)
- **Hábitos de Cantidad:** Controles rápidos y slider que actualiza en vivo el nivel cromático `0..4`.
- **Hábitos de Tiempo (`HabitTimerForegroundService`):**
  - Servicio en primer plano con notificación silenciosa localizada (`en`/`es`/`pt`) y controles `Pausar / Reanudar / Guardar`.
  - Basado estrictamente en `SystemClock.elapsedRealtime()` + persistencia en `active_timer_state` (Room) para exactitud total con pantalla bloqueada o reinicio de Activity.
- **Edición Semanal:** Tocar días anteriores de la semana actual en plan Gratis requiere desbloqueo de 15 min mediante **Video Recompensado (`UNLOCK_WEEK_LOGS`)**.

### 4.3 Mapa Tipo GitHub (21 Días -> 365 Días) y Estadísticas
- **`Consolidation21DaysCard` (`3 × 7` en `Canvas`):** Muestra los primeros 21 días hasta consolidar el hábito (`consolidated_days_count == 21`).
- **`GitHubContributionHeatmap` (`52 × 7` en `Canvas`):** Se desbloquea en el día 22+, resaltando el bloque fundacional de 21 días y localizando nombres de meses y días según `en`, `es` o `pt`.
- **`HabitStatsScreen`:** Total de horas/unidades acumuladas hacia el **Deseo**, racha actual vs mejor racha, adherencia `%` y gráficas ligeras en `Canvas` sin librerías externas.
- **Paywall Memorialo Pro:** Muestra **`$2.99 USD / mes`** y **`$24.99 USD / año` (30% OFF)** completamente localizado en `en`, `es` y `pt`.
