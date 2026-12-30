import { Injectable, Logger, OnModuleInit } from '@nestjs/common';
import { resendApiKey, resendFromEmail } from '../common/config';

export interface SentResetCode {
  to: string;
  code: string;
  ttlMinutes: number;
}

/**
 * Sends password reset codes through Resend.
 * Tests (NODE_ENV=test) never call the network; they read [outbox].
 * The code is never logged.
 */
@Injectable()
export class MailService implements OnModuleInit {
  private readonly logger = new Logger('MailService');
  readonly outbox: SentResetCode[] = [];

  onModuleInit(): void {
    if (process.env.NODE_ENV === 'test') return;
    if (!resendApiKey() || !resendFromEmail()) {
      if (process.env.NODE_ENV === 'production') {
        throw new Error('RESEND_API_KEY and RESEND_FROM_EMAIL must be set in production.');
      }
      this.logger.warn(
        'RESEND_API_KEY or RESEND_FROM_EMAIL is not set. Password reset emails will not be sent.',
      );
    }
  }

  async sendPasswordResetCode(to: string, code: string, ttlMinutes: number): Promise<void> {
    if (process.env.NODE_ENV === 'test') {
      this.outbox.push({ to, code, ttlMinutes });
      return;
    }
    const key = resendApiKey();
    const from = resendFromEmail();
    if (!key || !from) {
      throw new Error('Email sending is not configured.');
    }
    const response = await fetch('https://api.resend.com/emails', {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${key}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        from,
        to: [to],
        subject: 'Your HabitWork password reset code',
        text:
          `Your HabitWork password reset code is ${code}. ` +
          `It expires in ${ttlMinutes} minutes. ` +
          'If you did not ask for a reset, you can ignore this email.',
        html:
          `<p>Your HabitWork password reset code is <strong>${code}</strong>.</p>` +
          `<p>It expires in ${ttlMinutes} minutes.</p>` +
          '<p>If you did not ask for a reset, you can ignore this email.</p>',
      }),
    });
    if (!response.ok) {
      const body = await response.text().catch(() => '');
      this.logger.error(
        `Resend email failed with status ${response.status}: ${body.slice(0, 200)}`,
      );
      throw new Error('Could not send password reset email.');
    }
  }

  clearOutbox(): void {
    this.outbox.length = 0;
  }
}
