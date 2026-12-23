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
    const res = host.switchToHttp().getResponse();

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
