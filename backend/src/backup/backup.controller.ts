import {
  Controller,
  Delete,
  Get,
  HttpCode,
  Put,
  Req,
  Res,
  Headers,
} from '@nestjs/common';
import { CurrentUserId } from '../common/current-user.decorator';
import { BackupService } from './backup.service';

@Controller('backup')
export class BackupController {
  constructor(private readonly backup: BackupService) {}

  @Get()
  metadata(@CurrentUserId() userId: string) {
    return this.backup.metadata(userId);
  }

  @Put()
  upload(
    @CurrentUserId() userId: string,
    @Req() req: any,
    @Headers('x-backup-base-revision') baseRevision?: string,
    @Headers('x-device-label') deviceLabel?: string,
    @Headers('x-idempotency-key') idempotencyKey?: string,
  ) {
    const rawBody: Buffer | undefined = req.rawBody;
    return this.backup.upload(userId, rawBody, baseRevision, deviceLabel, idempotencyKey);
  }

  @Get('download')
  async download(@CurrentUserId() userId: string, @Res() res: any) {
    const row = await this.backup.download(userId);
    res.setHeader('Content-Type', 'application/json; charset=utf-8');
    res.setHeader('X-Backup-Revision', String(row.revision));
    res.setHeader('X-Backup-SHA256', row.payloadSha256);
    res.setHeader('X-Backup-Updated-At', row.updatedAt.toISOString());
    if (row.deviceLabel) {
      res.setHeader('X-Device-Label', row.deviceLabel);
    }
    res.status(200).send(Buffer.from(row.payload));
  }

  @Delete()
  @HttpCode(204)
  async remove(@CurrentUserId() userId: string) {
    await this.backup.remove(userId);
  }
}
