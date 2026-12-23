import { Body, Controller, Headers, HttpCode, Post } from '@nestjs/common';
import { Public } from '../common/public.decorator';
import { CurrentUserId } from '../common/current-user.decorator';
import { AuthService } from './auth.service';
import { LoginDto, LogoutDto, RefreshDto, RegisterDto } from './auth.dto';

@Controller()
export class AuthController {
  constructor(private readonly auth: AuthService) {}

  @Public()
  @Post('auth/register')
  register(@Body() dto: RegisterDto, @Headers('x-device-label') deviceLabel?: string) {
    return this.auth.register(dto, deviceLabel);
  }

  @Public()
  @HttpCode(200)
  @Post('auth/login')
  login(@Body() dto: LoginDto, @Headers('x-device-label') deviceLabel?: string) {
    return this.auth.login(dto, deviceLabel);
  }

  @Public()
  @HttpCode(200)
  @Post('auth/refresh')
  refresh(@Body() dto: RefreshDto) {
    return this.auth.refresh(dto.refreshToken);
  }

  @Public()
  @HttpCode(204)
  @Post('auth/logout')
  async logout(@Body() dto: LogoutDto) {
    await this.auth.logout(dto.refreshToken);
  }

  @HttpCode(204)
  @Post('auth/logout-all')
  async logoutAll(@CurrentUserId() userId: string) {
    await this.auth.logoutAll(userId);
  }
}
