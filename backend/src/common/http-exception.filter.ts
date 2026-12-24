import {
  ArgumentsHost,
  Catch,
  ExceptionFilter,
  HttpException,
  HttpStatus,
  Logger,
} from '@nestjs/common';
import { AppError } from './errors';

@Catch()
export class AllExceptionsFilter implements ExceptionFilter {
  private readonly logger = new Logger('HttpError');

  catch(exception: unknown, host: ArgumentsHost) {
    const ctx = host.switchToHttp();
    const res = ctx.getResponse();
    const req = ctx.getRequest();
    const err = exception as any;
    if (err?.type === 'entity.too.large' || err?.status === 413) {
      return res.status(413).json({
        error: {
          code: 'BACKUP_TOO_LARGE',
          message: 'Your backup is larger than the 10 MB limit.',
        },
      });
    }
    if (err?.type === 'entity.parse.failed') {
      const isBackup = req?.method === 'PUT' && String(req?.originalUrl || req?.url || '').startsWith('/api/v1/backup');
      return res.status(isBackup ? 422 : 400).json({
        error: {
          code: isBackup ? 'BACKUP_INVALID' : 'VALIDATION_ERROR',
          message: isBackup
            ? 'HabitWork could not prepare this backup. The cloud copy did not change.'
            : 'Request body is not valid JSON.',
        },
      });
    }

    if (exception instanceof AppError) {
      if (exception.extraHeaders) {
        for (const [k, v] of Object.entries(exception.extraHeaders)) {
          res.setHeader(k, v);
        }
      }
      return res.status(exception.httpStatus).json({
        error: {
          code: exception.code,
          message: exception.message,
          ...(exception.field ? { field: exception.field } : {}),
          ...(exception.details ?? {}),
        },
      });
    }

    if (exception instanceof HttpException) {
      const status = exception.getStatus();
      const code =
        status === 400
          ? 'VALIDATION_ERROR'
          : status === 401
            ? 'UNAUTHENTICATED'
            : status === 403
              ? 'FORBIDDEN'
              : status === 404
                ? 'NOT_FOUND'
                : status === 409
                  ? 'CONFLICT'
                  : status === 429
                    ? 'RATE_LIMITED'
                    : status >= 500
                      ? 'INTERNAL_ERROR'
                      : 'ERROR';
      const message =
        status >= 500 ? 'Something went wrong.' : exception.message || 'Request failed.';
      return res.status(status).json({ error: { code, message } });
    }

    this.logger.error(exception instanceof Error ? exception.stack : String(exception));
    return res.status(HttpStatus.INTERNAL_SERVER_ERROR).json({
      error: { code: 'INTERNAL_ERROR', message: 'Something went wrong.' },
    });
  }
}
