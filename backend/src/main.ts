import 'reflect-metadata';
import { ValidationPipe } from '@nestjs/common';
import { NestFactory } from '@nestjs/core';
import { AppModule } from './app.module';
import { AllExceptionsFilter } from './common/http-exception.filter';
import { AppError } from './common/errors';
import { isBackupUpload, rawBackupBody } from './common/raw-backup';
import { applySecurity } from './common/security';

export function validationPipe(): ValidationPipe {
  return new ValidationPipe({
    transform: true,
    whitelist: true,
    stopAtFirstError: true,
    exceptionFactory: (errors) => {
      let field: string | undefined;
      let message = 'Check your input.';
      const walk = (errs: any[], prefix = '') => {
        for (const err of errs) {
          if (err.constraints) {
            const first = Object.values(err.constraints)[0] as string;
            field = prefix ? `${prefix}.${err.property}` : err.property;
            message = first;
            return true;
          }
          if (err.children && err.children.length > 0) {
            if (walk(err.children, prefix ? `${prefix}.${err.property}` : err.property)) {
              return true;
            }
          }
        }
        return false;
      };
      walk(errors);
      return new AppError(400, 'VALIDATION_ERROR', message, field);
    },
  });
}

async function bootstrap() {
  const express = require('express');
  const app = await NestFactory.create(AppModule, { logger: ['error', 'warn'], bodyParser: false });
  applySecurity(app);
  app.use((req: any, _res: any, next: any) => {
    if (isBackupUpload(req)) {
      rawBackupBody(req, _res, next);
      return;
    }
    next();
  });
  app.use(
    express.json({
      limit: '11mb',
    }),
  );
  app.setGlobalPrefix('api/v1');
  app.useGlobalPipes(validationPipe());
  app.useGlobalFilters(new AllExceptionsFilter());
  app.enableShutdownHooks();
  const port = Number(process.env.PORT || 8080);
  await app.listen(port, '0.0.0.0');
}

if (require.main === module) {
  bootstrap();
}
