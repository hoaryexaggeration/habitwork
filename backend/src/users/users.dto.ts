import { Transform } from 'class-transformer';
import {
  IsBoolean,
  IsEnum,
  IsOptional,
  IsString,
  Length,
  Matches,
  MaxLength,
  MinLength,
} from 'class-validator';
import { ReportReason } from '@prisma/client';

const trimLower = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim().toLowerCase() : value;
const trim = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim() : value;

export class UpdateMeDto {
  @IsOptional()
  @Transform(trim)
  @IsString({ message: 'Display name must be text.' })
  @Length(1, 50, { message: 'Display name must be 1 to 50 characters.' })
  displayName?: string;

  @IsOptional()
  @Transform(trim)
  @IsString({ message: 'Bio must be text.' })
  @MaxLength(200, { message: 'Bio must be 200 characters or less.' })
  bio?: string;

  @IsOptional()
  @Transform(trimLower)
  @IsString({ message: 'Username is required.' })
  @Matches(/^[a-z0-9_]{3,20}$/, {
    message: 'Username must be 3 to 20 characters: lowercase letters, numbers or underscore.',
  })
  username?: string;

  @IsOptional()
  @Transform(trim)
  @IsString({ message: 'Avatar initials must be text.' })
  @Matches(/^[A-Za-z0-9]{1,2}$/, { message: 'Avatar initials must be 1 or 2 letters or digits.' })
  avatarInitials?: string;
}

export class UpdatePrivacyDto {
  @IsOptional()
  @IsBoolean({ message: 'discoverable must be true or false.' })
  discoverable?: boolean;

  @IsOptional()
  @IsBoolean({ message: 'showBio must be true or false.' })
  showBio?: boolean;

  @IsOptional()
  @IsBoolean({ message: 'allowRequests must be true or false.' })
  allowRequests?: boolean;
}

export class DeleteMeDto {
  @IsString({ message: 'Password is required.' })
  @MinLength(1, { message: 'Password is required.' })
  password!: string;

  @IsString({ message: 'Type DELETE to confirm.' })
  @Matches(/^DELETE$/, { message: 'Type DELETE to confirm.' })
  confirm!: string;
}

export class BlockDto {
  @IsString({ message: 'User id is required.' })
  @MinLength(1, { message: 'User id is required.' })
  userId!: string;
}

export class ReportDto {
  @IsString({ message: 'User id is required.' })
  @MinLength(1, { message: 'User id is required.' })
  userId!: string;

  @IsEnum(ReportReason, { message: 'Choose a valid report reason.' })
  reason!: ReportReason;

  @IsOptional()
  @Transform(trim)
  @IsString({ message: 'Note must be text.' })
  @MaxLength(500, { message: 'Note must be 500 characters or less.' })
  note?: string;
}
