import type { SupportedLocale } from "@memorialo/shared-contracts";

export interface OutboundEmail {
  to: string;
  locale: SupportedLocale;
  subject: string;
  text: string;
  code?: string;
}

export interface EmailSender {
  send(message: OutboundEmail): Promise<void>;
}

export class ConsoleEmailSender implements EmailSender {
  public readonly sent: OutboundEmail[] = [];

  async send(message: OutboundEmail): Promise<void> {
    this.sent.push(message);
    if (process.env.NODE_ENV !== "test") {
      console.log(`[Email:${message.locale}] To=${message.to} Subject="${message.subject}"`);
    }
  }
}

export function buildPasswordResetEmail(
  to: string,
  locale: SupportedLocale,
  code: string,
): OutboundEmail {
  switch (locale) {
    case "es":
      return {
        to,
        locale,
        code,
        subject: "Memorialo — Tu código para restablecer la contraseña",
        text: `Hola,\n\nUsa este código de 6 dígitos para restablecer tu contraseña en Memorialo: ${code}\nEl código expira en 15 minutos.\n\nSi no solicitaste este cambio, puedes ignorar este correo.`,
      };
    case "pt":
      return {
        to,
        locale,
        code,
        subject: "Memorialo — Seu código para redefinir a senha",
        text: `Olá,\n\nUse este código de 6 dígitos para redefinir sua senha no Memorialo: ${code}\nO código expira em 15 minutos.\n\nSe você não solicitou esta alteração, ignore este e-mail.`,
      };
    case "en":
    default:
      return {
        to,
        locale: "en",
        code,
        subject: "Memorialo — Your password reset code",
        text: `Hello,\n\nUse this 6-digit code to reset your Memorialo password: ${code}\nThis code expires in 15 minutes.\n\nIf you did not request this change, you can safely ignore this email.`,
      };
  }
}
