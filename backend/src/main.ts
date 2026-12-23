import 'reflect-metadata';
import { ValidationPipe } from '@nestjs/common';
import { NestFactory } from '@nestjs/core';
import { AppModule } from './app.module';
import { AllExceptionsFilter } from './common/http-exception.filter';
import { AppError } from './common/errors';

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
  const app = await NestFactory.create(AppModule, { logger: ['error', 'warn'] });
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
