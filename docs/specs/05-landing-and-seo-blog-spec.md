# 05 — Landing Page de Memorialo y Blog SEO Trilingüe con GeoIP (`EN` / `ES` / `PT`)

## 1. Objetivos de la Web (`landing-blog/`)

1. **Experiencia Global Localizada (`Inglés`, `Español`, `Portugués`):** Detectar automáticamente el **país del visitante** al entrar a la web para mostrarle su idioma correspondiente (`en`, `es` o `pt`), permitiéndole cambiar manualmente de idioma en cualquier momento.
2. **Adquisición Orgánica Internacional (Blog SEO en 3 Idiomas):** Generar y posicionar contenido del blog en **Inglés, Español y Portugués** con arquitectura SEO multi-región impecable (`hreflang` recíproco, URLs localizadas, sitemaps por idioma y Core Web Vitals 100/100).
3. **Conversión Clara:** Mostrar la propuesta **Deseo -> Hábito -> Intensidad -> Frecuencia**, el mapa interactivo de 21 días y los precios oficiales (**Gratis** vs **Memorialo Pro a `$2.99/mes` o `$24.99/año` con 30% de descuento**).

---

## 2. Stack Técnico Web e Internacionalización (`Astro 5`)

- **Framework:** **Astro 5** en modo híbrido (`output: 'server'` con `@astrojs/node` standalone en Docker/producción + `export const prerender = true` en todas las páginas de `/[lang]/...` y artículos del blog para mantener velocidad estática instantánea TTFB `< 30 ms`, usando SSR únicamente en el middleware raíz de detección de país).
- **Configuración `i18n` en `astro.config.mjs`:**
  - `locales: ['en', 'es', 'pt']`
  - `defaultLocale: 'en'`
  - Estructura de rutas SEO limpias:
    - `/en/` y `/en/blog/[slug]/` (Inglés)
    - `/es/` y `/es/blog/[slug]/` (Español)
    - `/pt/` y `/pt/blog/[slug]/` (Portugués)

---

## 3. Detección Automática por País (`GeoIP`) + Selector Manual de Idioma

```mermaid
flowchart TD
    Req["Visitante entra a / (o ruta sin prefijo de idioma)"] --> Cookie{"¿Existe cookie 'memorialo_locale'\n(en | es | pt)?"}
    Cookie -->|"Sí (elección manual previa)"| RedirectCookie["Redirección 302 a /{cookie_locale}/"]
    Cookie -->|"No"| GeoIP["Leer País ISO-3166-1 alpha-2\n(CF-IPCountry / X-Vercel-IP-Country / X-Country-Code / GeoIP Lite)"]
    GeoIP --> MapCountry{"Mapeo País -> Idioma"}
    MapCountry -->|"BR, PT, AO, MZ, CV, GW, ST, TL"| PT["Mostrar Português (/pt/)"]
    MapCountry -->|"ES, MX, CO, AR, CL, PE, VE, EC, UY, PY, BO, CR, PA, DO, GT, HN, SV, NI, PR, GQ"| ES["Mostrar Español (/es/)"]
    MapCountry -->|"US, GB, CA, AU, resto del mundo"| EN["Mostrar English (/en/)"]
    MapCountry -->|"Sin header GeoIP (ej. localhost)"| AcceptLang["Fallback header Accept-Language -> pt / es / en"]
```

### 3.1 Reglas del Selector Manual (`<LanguageSwitcher />`)
- Visible en el **Header** y en el **Footer** de todas las páginas (`English | Español | Português`).
- Al seleccionar otro idioma:
  1. Escribe la cookie `memorialo_locale=<en|es|pt>; Path=/; Max-Age=31536000; SameSite=Lax` (la elección manual del usuario **siempre prevalece** sobre la detección por país en visitas futuras).
  2. En la Landing navega a `/{nuevo_idioma}/`.
  3. En un artículo del Blog (`/es/blog/como-consolidar-habito-21-dias/`), busca el artículo hermano mediante `translationKey` y navega directamente a su versión traducida (`/en/blog/how-to-consolidate-habit-21-days/` o `/pt/blog/como-consolidar-habito-21-dias/`).

---

## 4. Arquitectura de la Landing Page (`/[lang]/index.astro`)

Traducida íntegramente mediante diccionarios tipados (`src/i18n/ui.ts` en `en`, `es`, `pt`):

1. **Hero Section + Simulador Interactivo Trilingüe (`HabitPreviewWidget`):**
   - Muestra el ejemplo canónico adaptado al idioma activo (*Deseo / Desire / Desejo -> Hábito / Habit / Hábito -> 2 hr -> Daily / Diariamente*) animando el paso del **Mapa de Consolidación de 21 días** al **Heatmap Anual tipo GitHub**.
2. **Sección de los 4 Pilares del Hábito Base.**
3. **Bento Grid de Funcionalidades:** Modo 100% Offline + Sincronización con Cuenta por Correo, Cronómetro de Precisión, Estadísticas del Hábito y Congelador de Racha.
4. **Sección de Precios Oficiales (Selector Mensual / Anual):**
   - **Plan Gratis (`$0`):** Primeros 2 hábitos gratis, check-in diario, cronómetro y videos cortos opcionales para acciones clave (crear 3er+ hábito, habilitar registros de la semana, congelar racha).
   - **Memorialo Pro:**
     - **Mensual:** **`$2.99 USD / mes`** (`$2.99/mo`).
     - **Anual (Promoción 30% OFF):** **`$24.99 USD / año`** (`$24.99/yr` — etiqueta destacada *"Save 30%" / "Ahorra 30%" / "Economize 30%"*, equivalente a `$2.08/mes`).
     - Sin publicidad, hábitos ilimitados, edición histórica libre y congeladores de racha incluidos.
5. **Últimos Artículos del Blog en el idioma actual (`[lang]`) + Preguntas Frecuentes (`FAQPage`).**

---

## 5. Arquitectura del Blog SEO Multilenguaje (`/[lang]/blog/...`)

### 5.1 Esquema Content Collections (`src/content.config.ts`)
```typescript
import { defineCollection, z } from 'astro:content';

const blog = defineCollection({
  schema: z.object({
    lang: z.enum(['en', 'es', 'pt']),
    translationKey: z.string(), // Une las 3 versiones (en/es/pt) del mismo tema para hreflang y switcher
    title: z.string().max(65),
    description: z.string().min(110).max(160),
    pubDate: z.coerce.date(),
    updatedDate: z.coerce.date().optional(),
    author: z.string(),
    category: z.enum(['habit-science', 'productivity', 'career-growth', 'guides']),
    tags: z.array(z.string()),
    targetKeyword: z.string(),
    faqs: z.array(z.object({
      question: z.string(),
      answer: z.string()
    })).optional()
  })
});
```

### 5.2 Requisitos Técnicos SEO Internacional (`hreflang` + JSON-LD)
- **Etiquetas `hreflang` obligatorias en `<head>` de cada página y post:**
  ```html
  <link rel="canonical" href="https://memorialo.app/es/blog/consolidar-habito-21-dias/" />
  <link rel="alternate" hreflang="en" href="https://memorialo.app/en/blog/build-habit-in-21-days/" />
  <link rel="alternate" hreflang="es" href="https://memorialo.app/es/blog/consolidar-habito-21-dias/" />
  <link rel="alternate" hreflang="pt" href="https://memorialo.app/pt/blog/criar-habito-em-21-dias/" />
  <link rel="alternate" hreflang="x-default" href="https://memorialo.app/en/blog/build-habit-in-21-days/" />
  ```
- **Atributo `<html lang={lang}>`** dinámico (`en`, `es`, `pt`) y `og:locale` (`en_US`, `es_ES`, `pt_BR`).
- **Feeds RSS por idioma:** `/en/rss.xml`, `/es/rss.xml`, `/pt/rss.xml` + `sitemap-index.xml` unificado con anotaciones `xhtml:link` multi-idioma.
- **Datos Estructurados JSON-LD:** `SoftwareApplication` (precios `0.00`, `2.99` mensual y `24.99` anual USD), `BlogPosting` (`inLanguage: lang`), `BreadcrumbList` y `FAQPage`.

### 5.3 Clúster Semilla Multilenguaje (5 Temas Clave × 3 Idiomas = 15 Artículos MDX)
Cada uno de los 5 pilares temáticos se entrega redactado de forma nativa (no traducción literal robótica, sino atacando la keyword real de búsqueda en cada idioma) bajo `src/content/blog/{en,es,pt}/`:

1. **`21-day-consolidation`:**
   - `en`: *How to Consolidate a Habit in 21 Days: A Realistic Visual Guide*
   - `es`: *Cómo consolidar un hábito en 21 días: guía realista paso a paso*
   - `pt`: *Como consolidar um hábito em 21 dias: guia prático e visual*
2. **`desire-habit-intensity-method`:**
   - `en`: *The Desire-Habit-Intensity-Frequency Framework for Lasting Consistency*
   - `es`: *El método Deseo, Hábito, Intensidad y Frecuencia para no abandonar*
   - `pt`: *O método Desejo, Hábito, Intensidade e Frequência para manter a constância*
3. **`senior-developer-study-habit`:**
   - `en`: *Daily 2-Hour Study Habits to Become a Senior Software Developer*
   - `es`: *Hábitos de estudio diario (2 horas) para llegar a Senior Developer*
   - `pt`: *Hábitos de estudo diário (2 horas) para se tornar Senior Developer*
4. **`time-vs-quantity-tracking`:**
   - `en`: *Tracking Habits by Stopwatch Time vs. Repetitions: Which Works Best?*
   - `es`: *Medir hábitos con cronómetro vs por cantidad: cuál elegir*
   - `pt`: *Medir hábitos por tempo com cronômetro vs por quantidade: qual escolher*
5. **`streak-freeze-psychology`:**
   - `en`: *How to Protect Your Habit Streak Without Falling Into All-or-Nothing Guilt*
   - `es`: *Cómo congelar y proteger tu racha de hábitos sin caer en el abandono*
   - `pt`: *Como congelar e proteger sua ofensiva de hábitos sem desistir*
