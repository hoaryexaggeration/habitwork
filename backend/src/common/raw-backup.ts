// Reads the exact bytes of PUT /api/v1/backup before the global JSON parser.
// This keeps the uploaded snapshot unchanged and avoids a 400 from the parser
// for malformed JSON, so the backup validation can return 422 BACKUP_INVALID.
const MAX_BACKUP_BYTES = 10 * 1024 * 1024;

export function isBackupUpload(req: any): boolean {
  return req?.method === 'PUT' && req?.path === '/api/v1/backup';
}

export function rawBackupBody(req: any, _res: any, next: any): void {
  const chunks: Buffer[] = [];
  let size = 0;
  let tooLarge = false;
  req.on('data', (chunk: Buffer) => {
    size += chunk.length;
    if (size > MAX_BACKUP_BYTES) {
      tooLarge = true;
      chunks.length = 0;
      return;
    }
    if (!tooLarge) chunks.push(Buffer.from(chunk));
  });
  req.on('end', () => {
    req.rawBody = tooLarge ? Buffer.alloc(MAX_BACKUP_BYTES + 1) : Buffer.concat(chunks);
    next();
  });
  req.on('error', (err: unknown) => next(err));
}
