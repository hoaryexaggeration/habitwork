import { HttpException } from '@nestjs/common';

export class AppError extends HttpException {
  constructor(
    public readonly httpStatus: number,
    public readonly code: string,
    message: string,
    public readonly field?: string,
    public readonly extraHeaders?: Record<string, string>,
    public readonly details?: Record<string, unknown>,
  ) {
    super({ code, message, field }, httpStatus);
  }
}

export const backupIdempotencyConflict = () =>
  new AppError(
    409,
    'BACKUP_IDEMPOTENCY_CONFLICT',
    'This retry does not match the original upload.',
  );

export const backupChanged = (payloadSha256: string, revision: number) =>
  new AppError(409, 'BACKUP_CHANGED', 'The cloud copy is newer.', 'X-Backup-Base-Revision', undefined, {
    payloadSha256,
    revision,
  });

export const backupInvalid = (message: string) => new AppError(422, 'BACKUP_INVALID', message);
export const backupTooLarge = () =>
  new AppError(413, 'BACKUP_TOO_LARGE', 'Your backup is larger than the 10 MB limit.');
export const backupNotFound = () =>
  new AppError(404, 'BACKUP_NOT_FOUND', 'No cloud backup found for this account.');

export const badRequest = (message: string, field?: string) =>
  new AppError(400, 'VALIDATION_ERROR', message, field);

export const unauthenticated = (message = 'Sign in is required.', code = 'UNAUTHENTICATED') =>
  new AppError(401, code, message);

export const forbidden = (code: string, message: string) => new AppError(403, code, message);

export const notFound = (message = 'Not found.') => new AppError(404, 'NOT_FOUND', message);

export const conflict = (code: string, message: string, field?: string) =>
  new AppError(409, code, message, field);

export const rateLimited = (retryAfterSeconds: number) =>
  new AppError(429, 'RATE_LIMITED', 'Too many requests. Try again later.', undefined, {
    'Retry-After': String(Math.max(1, Math.ceil(retryAfterSeconds))),
  });

export const internalError = () => new AppError(500, 'INTERNAL_ERROR', 'Something went wrong.');
