import { Body, Controller, Headers, HttpCode, Post } from '@nestjs/common';
import { Public } from '../common/public.decorator';
import { CurrentUserId } from '../common/current-user.decorator';
import { AuthService } from './auth.service';
import { PasswordResetService } from './password-reset.service';
import { LoginDto, LogoutDto, RefreshDto, RegisterDto, ForgotPasswordDto, ResetPasswordDto } from './auth.dto';

@Controller()
export class AuthController {
  constructor(
    private readonly auth: AuthService,
    private readonly passwordReset: PasswordResetService,
  ) {}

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

  @Public()
  @HttpCode(202)
  @Post('auth/password/forgot')
  forgotPassword(@Body() dto: ForgotPasswordDto) {
    return this.passwordReset.requestReset(dto.email);
  }

  @Public()
  @HttpCode(200)
  @Post('auth/password/reset')
  resetPassword(@Body() dto: ResetPasswordDto) {
    return this.passwordReset.resetPassword(dto.email, dto.code, dto.newPassword);
  }
}
