import { Injectable } from '@nestjs/common';
import { createHash, randomBytes } from 'crypto';
import jwt from 'jsonwebtoken';
import { ACCESS_TOKEN_TTL, jwtSecret } from '../common/config';

@Injectable()
export class TokenService {
  signAccessToken(userId: string): string {
    return jwt.sign({}, jwtSecret(), {
      subject: userId,
      expiresIn: ACCESS_TOKEN_TTL,
      algorithm: 'HS256',
    });
  }

  verifyAccessToken(token: string): string {
    const payload = jwt.verify(token, jwtSecret(), { algorithms: ['HS256'] });
    if (typeof payload === 'string' || !payload.sub) {
      throw new Error('Invalid token payload');
    }
    return payload.sub;
  }

  newRefreshToken(): string {
    return randomBytes(32).toString('base64url');
  }

  hashRefreshToken(token: string): string {
    return createHash('sha256').update(token).digest('hex');
  }
}
