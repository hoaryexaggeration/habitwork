import { HttpException } from '@nestjs/common';

export class AppError extends HttpException {
  constructor(
    public readonly httpStatus: number,
    public readonly code: string,
    message: string,
    public readonly field?: string,
    public readonly extraHeaders?: Record<string, string>,
  ) {
    super({ code, message, field }, httpStatus);
  }
}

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
