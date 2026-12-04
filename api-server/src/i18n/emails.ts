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

export class ResendEmailSender implements EmailSender {
  constructor(
    private readonly apiKey: string,
    private readonly from: string,
  ) {}

  async send(message: OutboundEmail): Promise<void> {
    const escapedText = message.text
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/\n/g, "<br/>");

    const response = await fetch("https://api.resend.com/emails", {
      method: "POST",
      headers: {
        Authorization: `Bearer ${this.apiKey}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        from: this.from,
        to: [message.to],
        subject: message.subject,
        text: message.text,
        html: `<div style="font-family:Inter,Arial,sans-serif;max-width:520px;margin:0 auto;padding:24px;color:#111827;line-height:1.6;"><h2 style="margin:0 0 12px;color:#059669;">Memorialo</h2><p>${escapedText}</p></div>`,
      }),
    });

    if (!response.ok) {
      const body = await response.text().catch(() => "");
      throw new Error(`Resend API error (${response.status}): ${body.slice(0, 300)}`);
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
