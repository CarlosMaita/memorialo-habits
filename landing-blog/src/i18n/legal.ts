import type { SupportedLocale } from "@memorialo/shared-contracts";

export interface LegalSection {
  heading: string;
  paragraphs: string[];
  bullets?: string[];
}

export interface LegalPageContent {
  title: string;
  seoTitle: string;
  seoDescription: string;
  updatedLabel: string;
  intro: string;
  sections: LegalSection[];
}

export interface DeleteAccountContent extends LegalPageContent {
  inAppTitle: string;
  inAppSteps: string[];
  emailCtaLabel: string;
  emailSubject: string;
  emailBody: string;
}

export interface LegalBundle {
  footerLinks: {
    privacy: string;
    terms: string;
    deleteAccount: string;
  };
  privacy: LegalPageContent;
  terms: LegalPageContent;
  deleteAccount: DeleteAccountContent;
}

const SUPPORT_EMAIL = "support@memorialo.com";
const LAST_UPDATED = "2026-12-04";

export const LEGAL_CONTENT: Record<SupportedLocale, LegalBundle> = {
  en: {
    footerLinks: {
      privacy: "Privacy Policy",
      terms: "Terms of Service",
      deleteAccount: "Delete Account",
    },
    privacy: {
      title: "Privacy Policy",
      seoTitle: "Privacy Policy — Memorialo",
      seoDescription:
        "How Memorialo collects, uses, stores, and deletes your habit data, optional cloud account, and Google AdMob/Play Billing information.",
      updatedLabel: `Last updated: ${LAST_UPDATED}`,
      intro:
        "Memorialo is designed as an offline-first habit builder. You can track habits locally on your Android device without creating an account. This policy explains what data is processed when you use Memorialo, enable cloud sync, watch optional rewarded ads, or purchase Pro.",
      sections: [
        {
          heading: "1. Data We Collect",
          paragraphs: [
            "Depending on the features you choose to use, Memorialo processes the following categories of data:",
          ],
          bullets: [
            "Local Habit Data (Offline): Your desires, habits, intensity targets, daily logs, timer sessions, reminders, and visual theme preferences are stored locally in SQLite on your device.",
            "Account & Cloud Sync (Optional): If you register an account, we store your email address, a salted password hash (never plaintext), preferred language, and your synced habit records so you can restore them across devices.",
            "Purchases & Subscriptions: Paid plans are processed exclusively by Google Play Billing. We receive purchase tokens and plan status from Google to unlock Pro features; we never see or store your credit card details.",
            "Optional Rewarded Ads: On the Free plan, if you choose to watch an optional rewarded video ad, Google AdMob may process device advertising identifiers, IP address, and ad interaction metrics under Google's Privacy Policy.",
          ],
        },
        {
          heading: "2. How We Use Your Data",
          paragraphs: [
            "We use your information strictly to deliver and improve Memorialo. We do not sell your personal data to third parties.",
          ],
          bullets: [
            "Provide offline-first habit tracking and optional multi-device synchronization.",
            "Send transactional password-reset codes when you request account recovery.",
            "Validate Pro subscriptions, Lifetime purchases, and rewarded ad grants.",
            "Maintain security, prevent abuse, and diagnose service errors.",
          ],
        },
        {
          heading: "3. Third-Party Services",
          paragraphs: [
            "Memorialo relies on trusted infrastructure and platform providers to operate:",
          ],
          bullets: [
            "Google Play Services & Google Play Billing (app distribution and in-app purchases).",
            "Google AdMob (optional rewarded video ads on the Free plan).",
            "Transactional email delivery provider (exclusively for password recovery codes).",
          ],
        },
        {
          heading: "4. Data Retention & Your Rights",
          paragraphs: [
            "You remain in full control of your data at all times:",
          ],
          bullets: [
            "Export: You can export your local habits and daily logs in JSON or CSV format directly from Settings inside the Android app.",
            "Deletion: You can permanently delete your account and all synced server records at any time from Settings -> Account -> Delete Account, or by visiting our Delete Account page.",
            "Retention: Active account data is retained until you delete your account. Server operational logs expire automatically within 30 days.",
          ],
        },
        {
          heading: "5. Children's Privacy & Contact",
          paragraphs: [
            "Memorialo is not directed to children under 13 (or the minimum digital consent age in your country). If you have any privacy questions or data requests, contact us at " +
              SUPPORT_EMAIL +
              ".",
          ],
        },
      ],
    },
    terms: {
      title: "Terms of Service",
      seoTitle: "Terms of Service — Memorialo",
      seoDescription:
        "Terms governing your use of the Memorialo Android app, website, Free plan, and Pro subscriptions or Lifetime access.",
      updatedLabel: `Last updated: ${LAST_UPDATED}`,
      intro:
        "By downloading or using Memorialo (the Android application or memorialo.com), you agree to these Terms of Service. Please read them carefully.",
      sections: [
        {
          heading: "1. Use of the Service",
          paragraphs: [
            "Memorialo grants you a personal, non-exclusive, non-transferable license to use the app for personal habit tracking and productivity. You agree not to misuse the API, attempt unauthorized access, or interfere with service availability.",
          ],
        },
        {
          heading: "2. Accounts & Security",
          paragraphs: [
            "Creating a cloud account is optional. If you create one, you are responsible for keeping your password confidential and for activities under your account. You may delete your account permanently at any time.",
          ],
        },
        {
          heading: "3. Free Plan, Pro Subscriptions & Lifetime Access",
          paragraphs: [
            "Memorialo offers a Free plan (with optional rewarded ads for extra actions) and paid Pro options (Monthly, Annual, or Lifetime one-time access).",
          ],
          bullets: [
            "All payments, renewals, and cancellations are managed securely by Google Play.",
            "Subscriptions renew automatically unless canceled at least 24 hours before the end of the current billing period in your Google Play account settings.",
            "Lifetime access grants Pro features for the commercial lifetime of the Memorialo Android app without recurring fees.",
            "Refunds are handled according to Google Play's refund policy.",
          ],
        },
        {
          heading: "4. Disclaimer & Limitation of Liability",
          paragraphs: [
            "Memorialo is a personal productivity tool and does not provide medical, psychological, or financial advice. The service is provided 'as is' without warranties of uninterrupted availability. To the maximum extent permitted by law, Memorialo is not liable for indirect or consequential damages.",
          ],
        },
        {
          heading: "5. Changes & Contact",
          paragraphs: [
            "We may update these terms as the product evolves. Material changes will be reflected by the updated date on this page. Questions? Email " +
              SUPPORT_EMAIL +
              ".",
          ],
        },
      ],
    },
    deleteAccount: {
      title: "Delete Your Memorialo Account",
      seoTitle: "Delete Account — Memorialo",
      seoDescription:
        "How to permanently delete your Memorialo account and all associated cloud habit data immediately in-app or by email request.",
      updatedLabel: `Last updated: ${LAST_UPDATED}`,
      intro:
        "You can permanently delete your Memorialo cloud account and all synced habit history at any time. Deletion is irreversible.",
      inAppTitle: "Option 1: Instant Deletion Inside the Android App (Recommended)",
      inAppSteps: [
        "Open the Memorialo app on your Android phone.",
        "Tap the Settings icon in the top bar.",
        "Scroll to the Account section and tap 'Delete account'.",
        "Confirm the permanent deletion dialog. Your server account, synced habits, daily logs, timer sessions, and local device data/alarms are erased immediately.",
      ],
      emailCtaLabel: "Request Account Deletion by Email",
      emailSubject: "Delete Memorialo Account",
      emailBody:
        "Hello Memorialo team,\n\nPlease permanently delete my Memorialo account and all associated cloud data.\n\nRegistered account email: [your-email@example.com]\n",
      sections: [
        {
          heading: "Option 2: Request Deletion Without the App",
          paragraphs: [
            "If you already uninstalled Memorialo and want us to delete your cloud account, send an email from your registered email address to " +
              SUPPORT_EMAIL +
              " with the subject 'Delete Memorialo Account'. We verify ownership and complete deletion within 7 business days.",
          ],
        },
        {
          heading: "What Data Is Deleted vs. Retained",
          paragraphs: [
            "When your account is deleted:",
          ],
          bullets: [
            "Permanently deleted: Your user profile, email address, password hash, refresh tokens, synced habits, daily logs, timer sessions, and streak freezes.",
            "Subscriptions: Deleting your Memorialo account does not automatically cancel an active Google Play subscription; please cancel any recurring subscription in Google Play -> Payments & subscriptions.",
            "Retained briefly: Standard anonymized security/access logs rotate and expire automatically within 30 days. Purchase records required by Google Play are managed by Google.",
          ],
        },
      ],
    },
  },
  es: {
    footerLinks: {
      privacy: "Política de Privacidad",
      terms: "Términos de Servicio",
      deleteAccount: "Eliminar Cuenta",
    },
    privacy: {
      title: "Política de Privacidad",
      seoTitle: "Política de Privacidad — Memorialo",
      seoDescription:
        "Cómo Memorialo recopila, utiliza, almacena y elimina tus datos de hábitos, cuenta opcional en la nube y datos de Google AdMob/Play Billing.",
      updatedLabel: `Última actualización: ${LAST_UPDATED}`,
      intro:
        "Memorialo está diseñada como una app offline-first para construir hábitos. Puedes registrar tus hábitos localmente en tu teléfono Android sin crear una cuenta. Esta política explica qué datos se procesan cuando usas Memorialo, activas la sincronización en la nube, ves anuncios recompensados opcionales o adquieres Pro.",
      sections: [
        {
          heading: "1. Datos que recopilamos",
          paragraphs: [
            "Según las funciones que decidas utilizar, Memorialo procesa las siguientes categorías de datos:",
          ],
          bullets: [
            "Datos locales de hábitos (Offline): Tus deseos, hábitos, metas de intensidad, registros diarios, sesiones de cronómetro, recordatorios y tema visual se guardan localmente en SQLite en tu dispositivo.",
            "Cuenta y sincronización en la nube (Opcional): Si creas una cuenta, guardamos tu correo electrónico, un hash seguro de tu contraseña (nunca en texto plano), tu idioma preferido y tus hábitos sincronizados para restaurarlos entre dispositivos.",
            "Compras y suscripciones: Los planes de pago se procesan exclusivamente mediante Google Play Billing. Recibimos únicamente los tokens y el estado de compra para activar Pro; nunca vemos ni almacenamos los datos de tu tarjeta.",
            "Anuncios recompensados opcionales: En el plan Gratis, si decides ver un video recompensado opcional, Google AdMob puede procesar identificadores publicitarios del dispositivo, dirección IP y métricas de interacción bajo la Política de Privacidad de Google.",
          ],
        },
        {
          heading: "2. Cómo usamos tus datos",
          paragraphs: [
            "Usamos tu información únicamente para operar y mejorar Memorialo. Nunca vendemos tus datos personales a terceros.",
          ],
          bullets: [
            "Brindar seguimiento offline-first de hábitos y sincronización opcional en la nube.",
            "Enviar correos transaccionales con códigos de recuperación de contraseña cuando lo solicites.",
            "Validar suscripciones Pro, compras Lifetime y recompensas por anuncios.",
            "Mantener la seguridad, prevenir abusos y diagnosticar fallos del servicio.",
          ],
        },
        {
          heading: "3. Servicios de terceros",
          paragraphs: [
            "Memorialo utiliza proveedores confiables para operar:",
          ],
          bullets: [
            "Google Play Services y Google Play Billing (distribución y pagos dentro de la app).",
            "Google AdMob (videos recompensados opcionales en el plan Gratis).",
            "Proveedor de correo transaccional (exclusivamente para códigos de recuperación de contraseña).",
          ],
        },
        {
          heading: "4. Retención y tus derechos",
          paragraphs: [
            "Mantienes el control total sobre tus datos en todo momento:",
          ],
          bullets: [
            "Exportación: Puedes exportar tus hábitos y registros diarios en formato JSON o CSV directamente desde Ajustes dentro de la app Android.",
            "Eliminación: Puedes eliminar permanentemente tu cuenta y todos tus datos en el servidor en cualquier momento desde Ajustes -> Cuenta -> Eliminar cuenta, o desde nuestra página de Eliminación de Cuenta.",
            "Retención: Los datos de cuentas activas se conservan hasta que elimines tu cuenta. Los logs técnicos del servidor expiran automáticamente en un máximo de 30 días.",
          ],
        },
        {
          heading: "5. Privacidad de menores y contacto",
          paragraphs: [
            "Memorialo no está dirigida a menores de 13 años (o la edad mínima de consentimiento digital en tu país). Si tienes dudas o solicitudes sobre privacidad, escríbenos a " +
              SUPPORT_EMAIL +
              ".",
          ],
        },
      ],
    },
    terms: {
      title: "Términos de Servicio",
      seoTitle: "Términos de Servicio — Memorialo",
      seoDescription:
        "Términos que rigen el uso de la app Android Memorialo, su sitio web, el plan Gratis y los planes Pro o Lifetime.",
      updatedLabel: `Última actualización: ${LAST_UPDATED}`,
      intro:
        "Al descargar o usar Memorialo (la aplicación Android o memorialo.com), aceptas estos Términos de Servicio. Te recomendamos leerlos con atención.",
      sections: [
        {
          heading: "1. Uso del servicio",
          paragraphs: [
            "Memorialo te otorga una licencia personal, no exclusiva e intransferible para usar la app en el seguimiento de tus hábitos y productividad personal. Te comprometes a no abusar de la API, no intentar accesos no autorizados ni interferir con el servicio.",
          ],
        },
        {
          heading: "2. Cuentas y seguridad",
          paragraphs: [
            "Crear una cuenta en la nube es opcional. Si decides registrarte, eres responsable de mantener la confidencialidad de tu contraseña. Puedes eliminar tu cuenta de forma permanente en cualquier momento.",
          ],
        },
        {
          heading: "3. Plan Gratis, Suscripciones Pro y Acceso Lifetime",
          paragraphs: [
            "Memorialo ofrece un plan Gratis (con anuncios recompensados opcionales) y opciones Pro de pago (Mensual, Anual o pago único Lifetime).",
          ],
          bullets: [
            "Todos los pagos, renovaciones y cancelaciones se gestionan de forma segura a través de Google Play.",
            "Las suscripciones se renuevan automáticamente salvo que las canceles al menos 24 horas antes del final del periodo vigente desde Google Play.",
            "El acceso Lifetime otorga todas las funciones Pro durante la vida comercial de la app Memorialo en Android sin cobros recurrentes.",
            "Los reembolsos se rigen por las políticas de reembolso de Google Play.",
          ],
        },
        {
          heading: "4. Exención y limitación de responsabilidad",
          paragraphs: [
            "Memorialo es una herramienta de productividad personal y no sustituye asesoramiento médico, psicológico ni financiero. El servicio se ofrece 'tal cual' y, en la máxima medida permitida por la ley, Memorialo no responde por daños indirectos o consecuentes.",
          ],
        },
        {
          heading: "5. Cambios y contacto",
          paragraphs: [
            "Podemos actualizar estos términos conforme evoluciona el producto. Cualquier cambio relevante se reflejará en la fecha de actualización de esta página. Dudas: " +
              SUPPORT_EMAIL +
              ".",
          ],
        },
      ],
    },
    deleteAccount: {
      title: "Eliminar tu cuenta de Memorialo",
      seoTitle: "Eliminar Cuenta — Memorialo",
      seoDescription:
        "Cómo eliminar permanentemente tu cuenta de Memorialo y todos tus datos de hábitos en la nube al instante desde la app o por correo.",
      updatedLabel: `Última actualización: ${LAST_UPDATED}`,
      intro:
        "Puedes eliminar permanentemente tu cuenta en la nube de Memorialo y todo tu historial sincronizado en cualquier momento. Esta acción es irreversible.",
      inAppTitle: "Opción 1: Eliminación instantánea desde la app Android (Recomendada)",
      inAppSteps: [
        "Abre la app Memorialo en tu teléfono Android.",
        "Toca el ícono de Ajustes en la barra superior.",
        "Baja hasta la sección Cuenta y toca 'Eliminar cuenta'.",
        "Confirma la eliminación permanente. Tu cuenta en el servidor, hábitos sincronizados, registros diarios, sesiones de cronómetro y alarmas/datos locales se borran de inmediato.",
      ],
      emailCtaLabel: "Solicitar eliminación de cuenta por correo",
      emailSubject: "Eliminar cuenta de Memorialo",
      emailBody:
        "Hola equipo de Memorialo,\n\nPor favor eliminen permanentemente mi cuenta de Memorialo y todos los datos asociados en la nube.\n\nCorreo registrado en la cuenta: [tu-correo@ejemplo.com]\n",
      sections: [
        {
          heading: "Opción 2: Solicitar eliminación sin tener la app instalada",
          paragraphs: [
            "Si ya desinstalaste Memorialo y deseas borrar tu cuenta en la nube, envía un correo desde tu dirección registrada a " +
              SUPPORT_EMAIL +
              " con el asunto 'Eliminar cuenta de Memorialo'. Verificaremos la titularidad y completaremos el borrado en un plazo máximo de 7 días hábiles.",
          ],
        },
        {
          heading: "Qué datos se eliminan y qué se conserva",
          paragraphs: [
            "Al eliminar tu cuenta:",
          ],
          bullets: [
            "Se elimina permanentemente: Tu perfil, correo electrónico, hash de contraseña, tokens de sesión, hábitos sincronizados, registros diarios, sesiones de cronómetro y congelaciones de racha.",
            "Suscripciones: Eliminar tu cuenta de Memorialo no cancela automáticamente una suscripción activa en Google Play; recuerda cancelarla en Google Play -> Pagos y suscripciones.",
            "Retención temporal: Los registros técnicos anonimizados de seguridad expiran automáticamente en un máximo de 30 días. Los comprobantes fiscales de compra son administrados por Google Play.",
          ],
        },
      ],
    },
  },
  pt: {
    footerLinks: {
      privacy: "Política de Privacidade",
      terms: "Termos de Serviço",
      deleteAccount: "Excluir Conta",
    },
    privacy: {
      title: "Política de Privacidade",
      seoTitle: "Política de Privacidade — Memorialo",
      seoDescription:
        "Como o Memorialo coleta, utiliza, armazena e exclui seus dados de hábitos, conta opcional na nuvem e informações do Google AdMob/Play Billing.",
      updatedLabel: `Última atualização: ${LAST_UPDATED}`,
      intro:
        "O Memorialo foi criado como um aplicativo offline-first para construir hábitos. Você pode registrar hábitos localmente no seu Android sem criar conta. Esta política explica quais dados são tratados ao usar o Memorialo, ativar a sincronização na nuvem, assistir a anúncios premiados opcionais ou assinar o Pro.",
      sections: [
        {
          heading: "1. Dados que coletamos",
          paragraphs: [
            "Dependendo dos recursos que você escolher usar, o Memorialo processa as seguintes categorias de dados:",
          ],
          bullets: [
            "Dados locais de hábitos (Offline): Seus desejos, hábitos, metas de intensidade, registros diários, sessões de cronômetro, lembretes e tema visual ficam salvos localmente em SQLite no dispositivo.",
            "Conta e sincronização na nuvem (Opcional): Ao criar uma conta, armazenamos seu e-mail, um hash seguro da senha (nunca em texto puro), idioma preferido e seus hábitos sincronizados para restauração em outros dispositivos.",
            "Compras e assinaturas: Os planos pagos são processados exclusivamente pelo Google Play Billing. Recebemos apenas tokens e status da compra para liberar o Pro; nunca vemos nem guardamos dados do seu cartão.",
            "Anúncios premiados opcionais: No plano Grátis, se você optar por assistir a um anúncio premiado, o Google AdMob pode processar identificadores de publicidade, endereço IP e métricas sob a Política de Privacidade do Google.",
          ],
        },
        {
          heading: "2. Como usamos seus dados",
          paragraphs: [
            "Usamos suas informações estritamente para operar e melhorar o Memorialo. Nunca vendemos seus dados pessoais a terceiros.",
          ],
          bullets: [
            "Oferecer acompanhamento offline-first e sincronização opcional entre dispositivos.",
            "Enviar códigos transacionais de recuperação de senha quando solicitados.",
            "Validar assinaturas Pro, compras Vitalícias (Lifetime) e recompensas de anúncios.",
            "Manter a segurança, prevenir abusos e diagnosticar erros técnicos.",
          ],
        },
        {
          heading: "3. Serviços de terceiros",
          paragraphs: [
            "O Memorialo utiliza provedores confiáveis para funcionar:",
          ],
          bullets: [
            "Google Play Services e Google Play Billing (distribuição e compras no app).",
            "Google AdMob (anúncios premiados opcionais no plano Grátis).",
            "Provedor de e-mail transacional (exclusivamente para recuperação de senha).",
          ],
        },
        {
          heading: "4. Retenção e seus direitos",
          paragraphs: [
            "Você mantém controle total dos seus dados a qualquer momento:",
          ],
          bullets: [
            "Exportação: Você pode exportar seus hábitos e registros diários em JSON ou CSV diretamente em Configurações no app Android.",
            "Exclusão: Você pode excluir permanentemente sua conta e todos os registros sincronizados em Configurações -> Conta -> Excluir conta, ou pela nossa página de Exclusão de Conta.",
            "Retenção: Os dados de contas ativas permanecem armazenados até você excluir sua conta. Logs técnicos do servidor expiram automaticamente em até 30 dias.",
          ],
        },
        {
          heading: "5. Privacidade infantil e contato",
          paragraphs: [
            "O Memorialo não é direcionado a crianças menores de 13 anos (ou idade mínima legal em seu país). Para dúvidas ou solicitações de privacidade, escreva para " +
              SUPPORT_EMAIL +
              ".",
          ],
        },
      ],
    },
    terms: {
      title: "Termos de Serviço",
      seoTitle: "Termos de Serviço — Memorialo",
      seoDescription:
        "Termos que regem o uso do aplicativo Android Memorialo, do site, do plano Grátis e dos planos Pro ou Vitalício.",
      updatedLabel: `Última atualização: ${LAST_UPDATED}`,
      intro:
        "Ao baixar ou usar o Memorialo (aplicativo Android ou memorialo.com), você concorda com estes Termos de Serviço.",
      sections: [
        {
          heading: "1. Uso do serviço",
          paragraphs: [
            "O Memorialo concede uma licença pessoal, não exclusiva e intransferível para acompanhar seus hábitos e produtividade. Você concorda em não abusar da API nem interferir na disponibilidade do serviço.",
          ],
        },
        {
          heading: "2. Contas e segurança",
          paragraphs: [
            "Criar conta na nuvem é opcional. Se você criar uma conta, é responsável pela confidencialidade da sua senha e pode excluí-la permanentemente a qualquer momento.",
          ],
        },
        {
          heading: "3. Plano Grátis, Assinaturas Pro e Acesso Vitalício",
          paragraphs: [
            "O Memorialo oferece um plano Grátis (com anúncios premiados opcionais) e opções Pro pagas (Mensal, Anual ou pagamento único Vitalício).",
          ],
          bullets: [
            "Todos os pagamentos, renovações e cancelamentos são gerenciados com segurança pelo Google Play.",
            "As assinaturas são renovadas automaticamente, salvo cancelamento com pelo menos 24 horas de antecedência nas configurações do Google Play.",
            "O acesso Vitalício (Lifetime) libera os recursos Pro durante toda a vida comercial do app Memorialo no Android sem cobranças recorrentes.",
            "Reembolsos seguem a política oficial do Google Play.",
          ],
        },
        {
          heading: "4. Isenção e limitação de responsabilidade",
          paragraphs: [
            "O Memorialo é uma ferramenta de produtividade pessoal e não substitui orientação médica, psicológica ou financeira. O serviço é fornecido 'como está', sem garantias de disponibilidade ininterrupta.",
          ],
        },
        {
          heading: "5. Alterações e contato",
          paragraphs: [
            "Podemos atualizar estes termos conforme o produto evolui. Dúvidas? Escreva para " +
              SUPPORT_EMAIL +
              ".",
          ],
        },
      ],
    },
    deleteAccount: {
      title: "Excluir sua conta do Memorialo",
      seoTitle: "Excluir Conta — Memorialo",
      seoDescription:
        "Como excluir permanentemente sua conta do Memorialo e todos os seus dados de hábitos na nuvem pelo app ou por e-mail.",
      updatedLabel: `Última atualização: ${LAST_UPDATED}`,
      intro:
        "Você pode excluir permanentemente sua conta na nuvem do Memorialo e todo o seu histórico sincronizado a qualquer momento. Esta ação é irreversível.",
      inAppTitle: "Opção 1: Exclusão instantânea dentro do app Android (Recomendada)",
      inAppSteps: [
        "Abra o app Memorialo no seu celular Android.",
        "Toque no ícone de Configurações na barra superior.",
        "Role até a seção Conta e toque em 'Excluir conta'.",
        "Confirme a exclusão permanente. Sua conta no servidor, hábitos sincronizados, registros diários, sessões de cronômetro e alarmes/dados locais são apagados imediatamente.",
      ],
      emailCtaLabel: "Solicitar exclusão de conta por e-mail",
      emailSubject: "Excluir conta do Memorialo",
      emailBody:
        "Olá equipe Memorialo,\n\nPor favor, excluam permanentemente minha conta do Memorialo e todos os dados associados na nuvem.\n\nE-mail cadastrado na conta: [seu-email@exemplo.com]\n",
      sections: [
        {
          heading: "Opção 2: Solicitar exclusão sem o aplicativo",
          paragraphs: [
            "Se você já desinstalou o Memorialo e deseja excluir sua conta na nuvem, envie um e-mail do seu endereço cadastrado para " +
              SUPPORT_EMAIL +
              " com o assunto 'Excluir conta do Memorialo'. Confirmaremos a titularidade e concluiremos a exclusão em até 7 dias úteis.",
          ],
        },
        {
          heading: "Quais dados são excluídos e o que é mantido",
          paragraphs: [
            "Ao excluir sua conta:",
          ],
          bullets: [
            "Excluído permanentemente: Seu perfil, e-mail, hash de senha, tokens de sessão, hábitos sincronizados, registros diários, sessões de cronômetro e congelamentos de sequência.",
            "Assinaturas: Excluir sua conta no Memorialo não cancela automaticamente uma assinatura ativa no Google Play; cancele em Google Play -> Pagamentos e assinaturas.",
            "Retenção breve: Logs técnicos anonimizados expiram automaticamente em até 30 dias. Registros fiscais de compra são gerenciados pelo Google Play.",
          ],
        },
      ],
    },
  },
};

export function getLegalContent(lang: SupportedLocale): LegalBundle {
  return LEGAL_CONTENT[lang] ?? LEGAL_CONTENT.en;
}
