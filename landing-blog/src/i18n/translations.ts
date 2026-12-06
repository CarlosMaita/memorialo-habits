import type { SupportedLocale } from "@memorialo/shared-contracts";

export interface UiCopy {
  lang: SupportedLocale;
  htmlLang: string;
  ogLocale: string;
  langName: string;
  seo: {
    homeTitle: string;
    homeDescription: string;
    blogTitle: string;
    blogDescription: string;
  };
  nav: {
    howItWorks: string;
    map21: string;
    pricing: string;
    blog: string;
    downloadAndroid: string;
    languageLabel: string;
  };
  hero: {
    title: string;
    subtitle: string;
    ctaPrimary: string;
    ctaSecondary: string;
    pillarsCaption: string;
  };
  simulator: {
    heading: string;
    subheading: string;
    desireLabel: string;
    habitLabel: string;
    intensityLabel: string;
    frequencyLabel: string;
    presetSrDev: string;
    presetRead: string;
    presetRun: string;
    stageConsolidation: string;
    stageConsolidated365: string;
    progressLabel: string;
    dayWord: string;
    clickHint: string;
    toggleToYear: string;
    toggleTo21: string;
    completeDayBtn: string;
    resetBtn: string;
    stopwatchBadge: string;
    quantityBadge: string;
    dailyWord: string;
  };
  pillars: {
    heading: string;
    subheading: string;
    items: Array<{
      number: string;
      name: string;
      example: string;
      description: string;
    }>;
  };
  features: {
    heading: string;
    subheading: string;
    items: Array<{
      title: string;
      description: string;
      detail: string;
    }>;
  };
  pricing: {
    heading: string;
    subheading: string;
    monthlyLabel: string;
    yearlyLabel: string;
    saveBadge: string;
    perMonth: string;
    perYear: string;
    billedMonthlyNote: string;
    billedYearlyNote: string;
    freeTitle: string;
    freePrice: string;
    freeSubtitle: string;
    freeFeatures: string[];
    freeCta: string;
    proTitle: string;
    proSubtitle: string;
    proFeatures: string[];
    proCta: string;
    biennialTitle: string;
    biennialBadge: string;
    biennialSubtitle: string;
    perTwoYears: string;
    billedBiennialNote: string;
    biennialFeatures: string[];
    biennialCta: string;
  };
  blogPreview: {
    heading: string;
    subheading: string;
    viewAll: string;
    readArticle: string;
    minRead: string;
  };
  faq: {
    heading: string;
    items: Array<{ question: string; answer: string }>;
  };
  blogPage: {
    breadcrumbHome: string;
    breadcrumbBlog: string;
    tocTitle: string;
    availableIn: string;
    articleCtaTitle: string;
    articleCtaBody: string;
    articleCtaButton: string;
    categories: Record<string, string>;
  };
  footer: {
    tagline: string;
    product: string;
    resources: string;
    languages: string;
    rights: string;
  };
}

export const TRANSLATIONS: Record<SupportedLocale, UiCopy> = {
  en: {
    lang: "en",
    htmlLang: "en",
    ogLocale: "en_US",
    langName: "English",
    seo: {
      homeTitle: "Memorialo — Habit Builder App with 21-Day GitHub Map & Stopwatch",
      homeDescription:
        "Turn your deepest desire into a lasting habit in 21 days. Offline-first Android app with stopwatch, intensity heatmap, habit stats, and cloud sync.",
      blogTitle: "Memorialo Journal — Science of Habits, Deep Work & 21-Day Consistency",
      blogDescription:
        "Practical guides on building habits in 21 days, tracking intensity with a stopwatch, protecting streaks, and staying consistent offline.",
    },
    nav: {
      howItWorks: "4 Pillars",
      map21: "21-Day Map",
      pricing: "Pricing",
      blog: "Blog",
      downloadAndroid: "Download Demo APK",
      languageLabel: "Language",
    },
    hero: {
      title: "Connect your daily Desire to your first 21 days of real action.",
      subtitle:
        "Memorialo structures every habit around Desire, Habit, Intensity, and Frequency. Built as a fast, lightweight offline-first Android app with a built-in stopwatch and GitHub-style intensity maps.",
      ctaPrimary: "Download Demo APK (Android)",
      ctaSecondary: "Try the 21-Day Map",
      pillarsCaption: "Example: Desire: Become a Sr. Developer · Habit: Study programming · 2 hr · Daily",
    },
    simulator: {
      heading: "Interactive 21-Day Consolidation Simulator",
      subheading: "Click any day cell to log intensity or simulate reaching day 21 to unlock the 365-day GitHub map.",
      desireLabel: "Desire / Motivation",
      habitLabel: "Habit (Recurring Action)",
      intensityLabel: "Intensity",
      frequencyLabel: "Frequency",
      presetSrDev: "Sr. Developer (2 hr/day)",
      presetRead: "Deep Reading (25 pages/day)",
      presetRun: "Endurance (45 min/day)",
      stageConsolidation: "Consolidation Stage (First 21 Days)",
      stageConsolidated365: "Habit Consolidated · 365-Day GitHub Map Unlocked",
      progressLabel: "Consolidated days",
      dayWord: "Day",
      clickHint: "Tap tiles to cycle intensity (0% -> 100%)",
      toggleToYear: "Preview 365-Day Map",
      toggleTo21: "Back to 21-Day Focus",
      completeDayBtn: "Simulate +5 Days",
      resetBtn: "Reset",
      stopwatchBadge: "Stopwatch Enabled",
      quantityBadge: "Quantity Check-in",
      dailyWord: "Daily",
    },
    pillars: {
      heading: "Every habit rests on four clear pillars",
      subheading: "Checkboxes alone forget why you started and how hard you worked. Memorialo captures the complete unit.",
      items: [
        {
          number: "01",
          name: "Desire (Motivation)",
          example: "\"Become a Sr. Developer\"",
          description: "Visible above your habit card every day so effort stays anchored to identity, not fleeting willpower.",
        },
        {
          number: "02",
          name: "Habit (Action)",
          example: "\"Study software engineering\"",
          description: "Clear, repeatable behavior free of vague intentions or bloated project-management noise.",
        },
        {
          number: "03",
          name: "Intensity (Time or Quantity)",
          example: "\"2 hours\" or \"20 pages\"",
          description: "Time-based habits automatically unlock a lock-screen-safe foreground stopwatch; quantity habits support instant increments.",
        },
        {
          number: "04",
          name: "Frequency (Cadence)",
          example: "\"Daily\" or \"5x / week\"",
          description: "Support for daily execution, custom weekday bitmasks, or flexible weekly quotas without false streak breaks.",
        },
      ],
    },
    features: {
      heading: "Engineered to feel instantaneous without internet",
      subheading: "Lightweight native Kotlin & Room SQLite on your phone, backed by idempotent email-account cloud sync.",
      items: [
        {
          title: "GitHub Map: 21 Days -> Full Year",
          description: "Master the foundational 3x7 consolidation grid first. On day 22, unlock your annual 52-week contribution graph with intensity shading from 0% to 100%.",
          detail: "5-level intensity scale",
        },
        {
          title: "Precision Stopwatch Service",
          description: "For time habits, start a monotonic foreground timer that keeps ticking accurately through screen locks, calls, and backgrounding.",
          detail: "Auto-logs daily intensity",
        },
        {
          title: "Offline-First, Sync by Email",
          description: "Start immediately offline with zero forced sign-ups. When ready, register with your email, pick your preferred language, and sync your local history to the cloud.",
          detail: "Sub-5ms local Room writes",
        },
        {
          title: "Deep Habit Statistics",
          description: "Track cumulative hours invested toward your desire, best vs. current streak, weekday consistency patterns, and 8-week adherence trends.",
          detail: "Zero-lag Canvas charts",
        },
      ],
    },
    pricing: {
      heading: "100% Free right now, supported by short video ads",
      subheading: "Enjoy full offline habit tracking, 21-day GitHub maps, stopwatch, themes, and widgets completely free with optional rewarded video ads. Ad-free Pro plans are coming soon.",
      monthlyLabel: "Monthly",
      yearlyLabel: "Annual",
      saveBadge: "Coming Soon",
      perMonth: "/mo",
      perYear: "/yr",
      billedMonthlyNote: "Coming soon · Planned via Google Play",
      billedYearlyNote: "Coming soon · Planned ad-free annual plan",
      freeTitle: "Free with Video Ads",
      freePrice: "$0",
      freeSubtitle: "Available today on Android — 100% free supported by short rewarded video ads.",
      freeFeatures: [
        "Full offline tracking, stopwatch & 3 visual themes",
        "21-day consecutive consolidation map & Home widget",
        "Short video ad to add a new habit",
        "Short video ad for your first daily achievement",
        "Short video ad to view deep habit statistics",
        "Short video ad to freeze a streak or edit past days",
      ],
      freeCta: "Download Free on Android",
      proTitle: "Memorialo Pro",
      proSubtitle: "Coming soon — 100% ad-free focus with unlimited habits and instant stats.",
      proFeatures: [
        "Zero ads anywhere in the app",
        "Unlimited active habits with no video gates",
        "Instant access to habit statistics & daily logs",
        "4 automatic streak freezes included every month",
        "Priority multi-device email cloud sync",
      ],
      proCta: "Coming Soon",
      biennialTitle: "Pro · Lifetime",
      biennialBadge: "Coming Soon",
      biennialSubtitle: "Coming soon — pay once and keep Memorialo Pro forever with zero renewals.",
      perTwoYears: "one-time",
      billedBiennialNote: "Coming soon · Planned one-time payment",
      biennialFeatures: [
        "Everything included in Memorialo Pro",
        "Zero ads & unlimited habits forever",
        "All visual themes & Home Screen widgets",
        "Full historical backup & JSON/CSV export",
        "Priority access to upcoming Pro features",
      ],
      biennialCta: "Coming Soon",
    },
    blogPreview: {
      heading: "From the Memorialo Journal",
      subheading: "Research-backed guides on habit consolidation, deep engineering study, and measurable discipline.",
      viewAll: "Browse all English guides",
      readArticle: "Read guide",
      minRead: "min read",
    },
    faq: {
      heading: "Frequently Asked Questions",
      items: [
        {
          question: "Does Memorialo work completely without an internet connection?",
          answer:
            "Yes. Every habit, stopwatch session, daily intensity log, and statistics chart lives locally in SQLite (Room) on Android. You can use the app offline indefinitely and optionally create an email account later to sync your local data to the cloud.",
        },
        {
          question: "How do the 21-day map and the 365-day GitHub map work together?",
          answer:
            "When you start a habit, Memorialo focuses your attention on a 21-day consolidation grid (3 weeks x 7 days) shaded by daily intensity. Once you log 21 qualifying days, the habit earns a Consolidated badge and unlocks the full 52-week GitHub-style contribution heatmap.",
        },
        {
          question: "What actions require watching a video in the Free plan?",
          answer:
            "Your first two habits, today's check-ins, and the stopwatch never interrupt you with ads. Watching a short rewarded video is only required on the Free plan when creating a 3rd+ habit, unlocking edits for earlier days in the current week, or activating a streak freeze. Memorialo Pro ($2.99/mo or $24.99/yr) removes all ads.",
        },
      ],
    },
    blogPage: {
      breadcrumbHome: "Home",
      breadcrumbBlog: "Blog",
      tocTitle: "On this page",
      availableIn: "Read in:",
      articleCtaTitle: "Put this habit into practice in 21 days",
      articleCtaBody:
        "Track your Desire, Habit, Intensity, and Frequency offline on Android with a built-in stopwatch and GitHub-style intensity map.",
      articleCtaButton: "Get Memorialo for Android",
      categories: {
        "habit-science": "Habit Science",
        memory: "Memory & Learning",
        methodologies: "Habit Methodologies",
        productivity: "Productivity",
        "career-growth": "Developer Growth",
        guides: "Memorialo Guides",
      },
    },
    footer: {
      tagline: "Desire · Habit · Intensity · Frequency. Fast, offline-first Android habit builder.",
      product: "Product",
      resources: "Resources",
      languages: "Languages",
      rights: "Memorialo. Built for consistent builders.",
    },
  },
  es: {
    lang: "es",
    htmlLang: "es",
    ogLocale: "es_ES",
    langName: "Español",
    seo: {
      homeTitle: "Memorialo — App de Hábitos con Mapa GitHub de 21 Días y Cronómetro",
      homeDescription:
        "Convierte tu deseo en un hábito real en 21 días. App Android ligera y offline-first con cronómetro, mapa de intensidad estilo GitHub y estadísticas.",
      blogTitle: "Blog de Memorialo — Ciencia de Hábitos, Disciplina y Consolidación en 21 Días",
      blogDescription:
        "Guías prácticas en español sobre cómo consolidar hábitos en 21 días, medir intensidad con cronómetro, proteger rachas y ser constante.",
    },
    nav: {
      howItWorks: "4 Pilares",
      map21: "Mapa 21 Días",
      pricing: "Precios",
      blog: "Blog",
      downloadAndroid: "Descargar APK Demo",
      languageLabel: "Idioma",
    },
    hero: {
      title: "Conecta tu Deseo diario con tus primeros 21 días de acción real.",
      subtitle:
        "Memorialo estructura cada hábito en Deseo, Hábito, Intensidad y Frecuencia. Una app Android ligera y veloz que guarda todo localmente sin internet y sincroniza con tu cuenta.",
      ctaPrimary: "Descargar APK Demo (Android)",
      ctaSecondary: "Probar Mapa de 21 Días",
      pillarsCaption: "Ejemplo: Deseo: Ser un Sr. Developer · Hábito: Estudiar programación · 2 hr · Diariamente",
    },
    simulator: {
      heading: "Simulador Interactivo de Consolidación (21 Días)",
      subheading: "Toca cualquier celda para registrar intensidad o simula llegar al día 21 para desbloquear el mapa anual estilo GitHub.",
      desireLabel: "Deseo o Motivación",
      habitLabel: "Hábito (Actividad recurrente)",
      intensityLabel: "Intensidad",
      frequencyLabel: "Frecuencia",
      presetSrDev: "Sr. Developer (2 hr/día)",
      presetRead: "Lectura Profunda (25 págs/día)",
      presetRun: "Resistencia (45 min/día)",
      stageConsolidation: "Etapa de Consolidación (Primeros 21 Días)",
      stageConsolidated365: "Hábito Consolidado · Mapa Anual GitHub Desbloqueado",
      progressLabel: "Días consolidados",
      dayWord: "Día",
      clickHint: "Toca los cuadros para variar la intensidad (0% -> 100%)",
      toggleToYear: "Ver Mapa Anual 365d",
      toggleTo21: "Volver a Vista 21 Días",
      completeDayBtn: "Simular +5 Días",
      resetBtn: "Reiniciar",
      stopwatchBadge: "Cronómetro Habilitado",
      quantityBadge: "Registro por Cantidad",
      dailyWord: "Diariamente",
    },
    pillars: {
      heading: "Todo hábito en su forma base tiene cuatro pilares",
      subheading: "Un simple check olvida por qué empezaste y cuánto esfuerzo dedicaste. Memorialo mide la unidad completa.",
      items: [
        {
          number: "01",
          name: "Deseo o Motivación",
          example: "\"Ser un Sr. Developer\"",
          description: "Siempre visible sobre tu tarjeta diaria para anclar tu disciplina a una meta identitaria real.",
        },
        {
          number: "02",
          name: "Hábito (Actividad)",
          example: "\"Estudiar programación\"",
          description: "La acción recurrente concreta, sin listas interminables ni distracciones innecesarias.",
        },
        {
          number: "03",
          name: "Intensidad (Tiempo o Cantidad)",
          example: "\"2 horas\" o \"20 páginas\"",
          description: "Si el hábito es por tiempo, habilita automáticamente un cronómetro en primer plano inmune a bloqueos.",
        },
        {
          number: "04",
          name: "Frecuencia",
          example: "\"Diariamente\" o \"5 días/sem\"",
          description: "Configura hábitos diarios, días específicos de la semana o metas semanales flexibles.",
        },
      ],
    },
    features: {
      heading: "Diseñada para ser ligera, rápida y funcionar sin internet",
      subheading: "Kotlin nativo y SQLite (Room) en Android con respaldo automático en tu cuenta por correo electrónico.",
      items: [
        {
          title: "Mapa tipo GitHub: 21 Días -> 365 Días",
          description: "Enfócate primero en completar tus primeros 21 días (3x7). Al lograrlo, se desbloquea el mapa histórico anual con escala de intensidad de 5 tonos.",
          detail: "Escala cromática 0% a 100%",
        },
        {
          title: "Cronómetro Integrado de Precisión",
          description: "Mide tus sesiones de tiempo con notificación persistente y precisión monotónica incluso si apagas la pantalla.",
          detail: "Suma automática al día",
        },
        {
          title: "Offline-First + Respaldo por Correo",
          description: "Empieza sin conexión ni registros forzados. Al crear tu cuenta por correo eliges tu idioma y subes tu historial local al servidor.",
          detail: "Escritura local < 5 ms",
        },
        {
          title: "Estadísticas del Hábito",
          description: "Visualiza horas o unidades acumuladas hacia tu Deseo, racha actual vs récord, adherencia por día de la semana y tendencia.",
          detail: "Gráficas nativas en Canvas",
        },
      ],
    },
    pricing: {
      heading: "Gratis hoy con videos publicitarios",
      subheading: "Por ahora Memorialo es 100% gratis financiado con videos cortos recompensados. Los planes Pro sin anuncios llegarán pronto.",
      monthlyLabel: "Mensual",
      yearlyLabel: "Anual",
      saveBadge: "Pronto",
      perMonth: "/mes",
      perYear: "/año",
      billedMonthlyNote: "Próximamente · Plan sin publicidad",
      billedYearlyNote: "Próximamente · Plan anual sin publicidad",
      freeTitle: "Gratis con Videos",
      freePrice: "$0",
      freeSubtitle: "Disponible hoy en Android — 100% gratis con videos publicitarios cortos.",
      freeFeatures: [
        "Seguimiento offline, cronómetro y 3 temas visuales",
        "Mapa consecutivo de 21 días y widget de inicio",
        "Video publicitario corto para agregar cada nuevo hábito",
        "Video corto al completar tu primer logro del día",
        "Video corto para ver estadísticas detalladas",
        "Video corto para congelar racha o editar días pasados",
      ],
      freeCta: "Descargar Gratis en Android",
      proTitle: "Memorialo Pro",
      proSubtitle: "Próximamente — experiencia 100% libre de anuncios y acceso instantáneo.",
      proFeatures: [
        "Cero publicidad en toda la aplicación",
        "Hábitos ilimitados sin esperar videos",
        "Acceso directo a estadísticas y logros diarios",
        "4 congeladores de racha incluidos cada mes",
        "Sincronización prioritaria multidispositivo",
      ],
      proCta: "Próximamente",
      biennialTitle: "Pro · De por vida",
      biennialBadge: "Pronto",
      biennialSubtitle: "Próximamente — paga una sola vez y conserva Memorialo Pro para siempre.",
      perTwoYears: "único",
      billedBiennialNote: "Próximamente · Pago único sin renovaciones",
      biennialFeatures: [
        "Todo lo incluido en Memorialo Pro",
        "Sin publicidad y con hábitos ilimitados para siempre",
        "Todos los temas visuales y widgets de inicio",
        "Respaldo histórico completo y exportación JSON/CSV",
        "Acceso prioritario a futuras funciones Pro",
      ],
      biennialCta: "Próximamente",
    },
    blogPreview: {
      heading: "Artículos del Blog de Memorialo",
      subheading: "Guías prácticas sobre consolidación de hábitos, estudio técnico diario y constancia sin excusas.",
      viewAll: "Ver todos los artículos en español",
      readArticle: "Leer artículo",
      minRead: "min de lectura",
    },
    faq: {
      heading: "Preguntas Frecuentes",
      items: [
        {
          question: "¿La app funciona sin internet?",
          answer:
            "Sí. Todos tus hábitos, sesiones del cronómetro, registros diarios y estadísticas se guardan localmente en SQLite (Room) dentro de tu teléfono. Cuando tengas conexión y te registres con tu correo, la app sincroniza automáticamente tus datos con la nube.",
        },
        {
          question: "¿Cómo funciona el mapa de los primeros 21 días?",
          answer:
            "Los primeros 21 días son la ventana crítica de consolidación. Memorialo muestra primero esa matriz de 21 días coloreada según la intensidad cumplida cada jornada. Al consolidar los 21 días, desbloqueas el mapa histórico anual estilo GitHub.",
        },
        {
          question: "¿Cuándo aparecen videos y qué incluye Memorialo Pro?",
          answer:
            "En la versión Gratis puedes empezar de inmediato; solo se muestra un video corto recompensado para acciones clave como crear un hábito adicional (a partir del 3ro), habilitar la edición de días pasados de la semana o congelar tu racha. Con Memorialo Pro ($2.99/mes o $24.99/año con 30% de descuento) eliminas por completo la publicidad.",
        },
      ],
    },
    blogPage: {
      breadcrumbHome: "Inicio",
      breadcrumbBlog: "Blog",
      tocTitle: "Contenido del artículo",
      availableIn: "Leer en:",
      articleCtaTitle: "Lleva este hábito a tus primeros 21 días hoy",
      articleCtaBody:
        "Define tu Deseo, Hábito, Intensidad y Frecuencia en Android con cronómetro integrado, modo offline y mapa tipo GitHub.",
      articleCtaButton: "Descargar Memorialo para Android",
      categories: {
        "habit-science": "Ciencia de Hábitos",
        memory: "Memoria y Aprendizaje",
        methodologies: "Metodologías",
        productivity: "Productividad",
        "career-growth": "Carrera Developer",
        guides: "Guías Memorialo",
      },
    },
    footer: {
      tagline: "Deseo · Hábito · Intensidad · Frecuencia. App Android ligera y offline-first.",
      product: "Producto",
      resources: "Recursos",
      languages: "Idiomas",
      rights: "Memorialo. Diseñada para construir constancia.",
    },
  },
  pt: {
    lang: "pt",
    htmlLang: "pt",
    ogLocale: "pt_BR",
    langName: "Português",
    seo: {
      homeTitle: "Memorialo — App de Hábitos com Mapa GitHub de 21 Dias e Cronômetro",
      homeDescription:
        "Transforme seu desejo em um hábito sólido em 21 dias. App Android leve e offline-first com cronômetro, mapa de intensidade estilo GitHub e estatísticas.",
      blogTitle: "Blog Memorialo — Ciência dos Hábitos, Foco e Consolidação em 21 Dias",
      blogDescription:
        "Guias práticos em português sobre como consolidar hábitos em 21 dias, medir intensidade com cronômetro, proteger sua ofensiva e manter constância.",
    },
    nav: {
      howItWorks: "4 Pilares",
      map21: "Mapa 21 Dias",
      pricing: "Preços",
      blog: "Blog",
      downloadAndroid: "Baixar APK Demo",
      languageLabel: "Idioma",
    },
    hero: {
      title: "Conecte seu Desejo diário aos seus primeiros 21 dias de ação real.",
      subtitle:
        "O Memorialo estrutura cada hábito em Desejo, Hábito, Intensidade e Frequência. Um app Android leve e rápido que funciona offline e sincroniza com sua conta por e-mail.",
      ctaPrimary: "Baixar APK Demo (Android)",
      ctaSecondary: "Testar Mapa de 21 Dias",
      pillarsCaption: "Exemplo: Desejo: Tornar-me Sr. Developer · Hábito: Estudar programação · 2 hr · Diariamente",
    },
    simulator: {
      heading: "Simulador Interativo de Consolidação (21 Dias)",
      subheading: "Toque em qualquer dia para registrar intensidade ou simule completar 21 dias para liberar o mapa anual estilo GitHub.",
      desireLabel: "Desejo ou Motivação",
      habitLabel: "Hábito (Atividade recorrente)",
      intensityLabel: "Intensidade",
      frequencyLabel: "Frequência",
      presetSrDev: "Sr. Developer (2 hr/dia)",
      presetRead: "Leitura Profunda (25 págs/dia)",
      presetRun: "Resistência (45 min/dia)",
      stageConsolidation: "Fase de Consolidação (Primeiros 21 Dias)",
      stageConsolidated365: "Hábito Consolidado · Mapa Anual GitHub Liberado",
      progressLabel: "Dias consolidados",
      dayWord: "Dia",
      clickHint: "Toque nos blocos para alternar a intensidade (0% -> 100%)",
      toggleToYear: "Ver Mapa Anual 365d",
      toggleTo21: "Voltar para Foco 21 Dias",
      completeDayBtn: "Simular +5 Dias",
      resetBtn: "Reiniciar",
      stopwatchBadge: "Cronômetro Ativado",
      quantityBadge: "Registro por Quantidade",
      dailyWord: "Diariamente",
    },
    pillars: {
      heading: "Todo hábito nasce de quatro pilares fundamentais",
      subheading: "Um simples check esquece o seu propósito e o tamanho do esforço. O Memorialo registra a fórmula completa.",
      items: [
        {
          number: "01",
          name: "Desejo ou Motivação",
          example: "\"Tornar-me um Sr. Developer\"",
          description: "Fica visível no topo do cartão do hábito para lembrar sua identidade e manter o foco nos dias difíceis.",
        },
        {
          number: "02",
          name: "Hábito (Ação)",
          example: "\"Estudar programação todos os dias\"",
          description: "Atividade recorrente clara e objetiva, sem poluição visual ou listas infinitas.",
        },
        {
          number: "03",
          name: "Intensidade (Tempo ou Quantidade)",
          example: "\"2 horas\" ou \"20 páginas\"",
          description: "Hábitos por tempo habilitam automaticamente um cronômetro em primeiro plano preciso mesmo com a tela bloqueada.",
        },
        {
          number: "04",
          name: "Frequência",
          example: "\"Diariamente\" ou \"5x / semana\"",
          description: "Suporte a rotina diária, dias específicos da semana ou metas semanais flexíveis.",
        },
      ],
    },
    features: {
      heading: "Projetado para ser instantâneo mesmo sem internet",
      subheading: "Kotlin nativo com SQLite (Room) no Android e sincronização incremental via conta por e-mail.",
      items: [
        {
          title: "Mapa estilo GitHub: 21 Dias -> 365 Dias",
          description: "Conquiste primeiro os 21 dias fundamentais (3x7). Ao consolidar o hábito, você desbloqueia a visão anual de 52 semanas.",
          detail: "Escala de intensidade em 5 níveis",
        },
        {
          title: "Cronômetro Nativo de Precisão",
          description: "Meça sessões de estudo ou treino com notificação ativa e cálculo monotônico sem perder segundos.",
          detail: "Soma automática no dia",
        },
        {
          title: "Offline-First + Conta por E-mail",
          description: "Comece offline sem cadastro obrigatório. Ao criar sua conta, escolha seu idioma e envie seu histórico local para a nuvem.",
          detail: "Gravação local < 5 ms",
        },
        {
          title: "Estatísticas do Hábito",
          description: "Acompanhe horas acumuladas rumo ao seu Desejo, sequência atual vs. recorde e consistência por dia da semana.",
          detail: "Gráficos leves em Canvas",
        },
      ],
    },
    pricing: {
      heading: "100% Grátis agora com vídeos publicitários",
      subheading: "No momento o Memorialo é totalmente gratuito com vídeos curtos premiados. Os planos Pro sem anúncios chegam em breve.",
      monthlyLabel: "Mensal",
      yearlyLabel: "Anual",
      saveBadge: "Em breve",
      perMonth: "/mês",
      perYear: "/ano",
      billedMonthlyNote: "Em breve · Plano sem anúncios",
      billedYearlyNote: "Em breve · Plano anual sem anúncios",
      freeTitle: "Grátis com Vídeos",
      freePrice: "$0",
      freeSubtitle: "Disponível hoje no Android — 100% grátis com vídeos publicitários curtos.",
      freeFeatures: [
        "Uso offline completo, cronômetro e 3 temas visuais",
        "Mapa consecutivo de 21 dias e widget na tela inicial",
        "Vídeo curto para adicionar cada novo hábito",
        "Vídeo curto para sua primeira conquista do dia",
        "Vídeo curto para abrir estatísticas completas",
        "Vídeo curto para congelar ofensiva ou editar dias passados",
      ],
      freeCta: "Baixar Grátis no Android",
      proTitle: "Memorialo Pro",
      proSubtitle: "Em breve — foco total sem anúncios e acesso imediato.",
      proFeatures: [
        "Zero publicidade em todo o aplicativo",
        "Hábitos ilimitados sem vídeos de desbloqueio",
        "Acesso direto a estatísticas e registros diários",
        "4 congelamentos de ofensiva incluídos por mês",
        "Sincronização prioritária em múltiplos aparelhos",
      ],
      proCta: "Em breve",
      biennialTitle: "Pro · Vitalício",
      biennialBadge: "Em breve",
      biennialSubtitle: "Em breve — pague uma única vez e tenha o Memorialo Pro para sempre.",
      perTwoYears: "único",
      billedBiennialNote: "Em breve · Pagamento único sem renovações",
      biennialFeatures: [
        "Tudo o que está incluído no Memorialo Pro",
        "Sem anúncios e hábitos ilimitados para sempre",
        "Todos os temas visuais e widgets na tela inicial",
        "Backup histórico completo e exportação JSON/CSV",
        "Acesso prioritário a futuros recursos Pro",
      ],
      biennialCta: "Em breve",
    },
    blogPreview: {
      heading: "Artigos do Blog Memorialo",
      subheading: "Conteúdo prático sobre ciência dos hábitos, estudos diários de programação e constância real.",
      viewAll: "Ver todos os artigos em português",
      readArticle: "Ler artigo",
      minRead: "min de leitura",
    },
    faq: {
      heading: "Perguntas Frequentes",
      items: [
        {
          question: "O Memorialo funciona totalmente sem internet?",
          answer:
            "Sim. Todos os hábitos, sessões do cronômetro, registros diários e estatísticas são armazenados localmente em SQLite (Room) no Android. Quando quiser, crie uma conta com seu e-mail para sincronizar tudo com a nuvem.",
        },
        {
          question: "Como funciona o mapa dos primeiros 21 dias?",
          answer:
            "Os 21 dias iniciais são o marco de consolidação de um hábito. O aplicativo destaca essa grade 3x7 com tons de intensidade e, após 21 dias concluídos, libera o mapa anual completo estilo GitHub.",
        },
        {
          question: "Como funciona a monetização e o plano Memorialo Pro?",
          answer:
            "Seus 2 primeiros hábitos, o registro de hoje e o cronômetro são sempre gratuitos. No plano Grátis, vídeos premiados aparecem apenas ao criar o 3º+ hábito, editar dias passados da semana ou congelar a sequência. O Memorialo Pro ($2.99/mês ou $24.99/ano com 30% de desconto) remove toda publicidade.",
        },
      ],
    },
    blogPage: {
      breadcrumbHome: "Início",
      breadcrumbBlog: "Blog",
      tocTitle: "Neste artigo",
      availableIn: "Ler em:",
      articleCtaTitle: "Coloque este hábito em prática pelos próximos 21 dias",
      articleCtaBody:
        "Acompanhe Desejo, Hábito, Intensidade e Frequência offline no Android com cronômetro nativo e mapa estilo GitHub.",
      articleCtaButton: "Baixar Memorialo para Android",
      categories: {
        "habit-science": "Ciência dos Hábitos",
        memory: "Memória e Aprendizagem",
        methodologies: "Metodologias",
        productivity: "Produtividade",
        "career-growth": "Carreira Dev",
        guides: "Guias Memorialo",
      },
    },
    footer: {
      tagline: "Desejo · Hábito · Intensidade · Frequência. App Android leve e offline-first.",
      product: "Produto",
      resources: "Recursos",
      languages: "Idiomas",
      rights: "Memorialo. Feito para construir constância.",
    },
  },
};

export function getUiCopy(locale: SupportedLocale): UiCopy {
  return TRANSLATIONS[locale];
}
