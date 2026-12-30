import { INestApplication } from '@nestjs/common';
import { Test } from '@nestjs/testing';
import { AppModule } from './app.module';
import { AllExceptionsFilter } from './common/http-exception.filter';
import { validationPipe } from './main';
import { isBackupUpload, rawBackupBody } from './common/raw-backup';
import { applySecurity } from './common/security';

export async function createTestApp(): Promise<INestApplication> {
  const moduleRef = await Test.createTestingModule({ imports: [AppModule] }).compile();
  const app = moduleRef.createNestApplication({ bodyParser: false });
  applySecurity(app);
  const express = require('express');
  app.use((req: any, _res: any, next: any) => {
    if (isBackupUpload(req)) {
      rawBackupBody(req, _res, next);
      return;
    }
    next();
  });
  app.use(express.json({ limit: '11mb' }));
  app.setGlobalPrefix('api/v1');
  app.useGlobalPipes(validationPipe());
  app.useGlobalFilters(new AllExceptionsFilter());
  await app.init();
  return app;
}
