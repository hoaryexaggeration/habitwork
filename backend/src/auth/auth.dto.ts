import { Transform } from 'class-transformer';
import { IsEmail, IsString, Length, Matches, MaxLength, MinLength } from 'class-validator';

const trimLower = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim().toLowerCase() : value;
const trim = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim() : value;

export class RegisterDto {
  @Transform(trimLower)
  @IsEmail({}, { message: 'Enter a valid email address.' })
  email!: string;

  @IsString({ message: 'Password is required.' })
  @Length(8, 128, { message: 'Password must be 8 to 128 characters.' })
  password!: string;

  @Transform(trimLower)
  @IsString({ message: 'Username is required.' })
  @Matches(/^[a-z0-9_]{3,20}$/, {
    message: 'Username must be 3 to 20 characters: lowercase letters, numbers or underscore.',
  })
  username!: string;

  @Transform(trim)
  @IsString({ message: 'Display name is required.' })
  @Length(1, 50, { message: 'Display name must be 1 to 50 characters.' })
  displayName!: string;
}

export class LoginDto {
  @Transform(trimLower)
  @IsEmail({}, { message: 'Enter a valid email address.' })
  email!: string;

  @IsString({ message: 'Password is required.' })
  @MinLength(1, { message: 'Password is required.' })
  @MaxLength(128, { message: 'Password is too long.' })
  password!: string;
}

export class RefreshDto {
  @IsString({ message: 'Refresh token is required.' })
  @MinLength(10, { message: 'Refresh token is invalid.' })
  refreshToken!: string;
}

export class LogoutDto {
  @IsString({ message: 'Refresh token is required.' })
  refreshToken!: string;
}

export class ForgotPasswordDto {
  @Transform(trimLower)
  @IsEmail({}, { message: 'Enter a valid email address.' })
  email!: string;
}

export class ResetPasswordDto {
  @Transform(trimLower)
  @IsEmail({}, { message: 'Enter a valid email address.' })
  email!: string;

  @Transform(trim)
  @IsString({ message: 'Enter the 6-digit code from your email.' })
  @Matches(/^\d{6}$/, { message: 'Enter the 6-digit code from your email.' })
  code!: string;

  @IsString({ message: 'Password is required.' })
  @Length(8, 128, { message: 'Password must be 8 to 128 characters.' })
  newPassword!: string;
}
