import { Transform } from 'class-transformer';
import {
  IsEnum,
  IsInt,
  IsOptional,
  IsString,
  Length,
  Matches,
  Max,
  MaxLength,
  Min,
} from 'class-validator';
import { ChallengeVisibility, ReactionType } from '@prisma/client';

const trim = ({ value }: { value: unknown }) => (typeof value === 'string' ? value.trim() : value);
const trimLower = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim().toLowerCase() : value;

export class CreateChallengeDto {
  @Transform(trim)
  @IsString({ message: 'Title is required.' })
  @Length(1, 80, { message: 'Title must be 1 to 80 characters.' })
  title!: string;

  @IsOptional()
  @Transform(trim)
  @IsString({ message: 'Description must be text.' })
  @MaxLength(280, { message: 'Description must be 280 characters or less.' })
  description?: string;

  @IsInt({ message: 'Duration must be a whole number of days.' })
  @Min(1, { message: 'Duration must be at least 1 day.' })
  @Max(365, { message: 'Duration must be 365 days or less.' })
  durationDays!: number;

  @IsEnum(ChallengeVisibility, { message: 'Choose public or private.' })
  visibility!: ChallengeVisibility;
}

export class InviteChallengeDto {
  @Transform(trimLower)
  @IsString({ message: 'Username is required.' })
  @Matches(/^[a-z0-9_]{3,20}$/, { message: 'Enter a valid username.' })
  username!: string;
}

export class CheckInDto {
  @Transform(trim)
  @IsString({ message: 'Choose a day to check in.' })
  @Matches(/^\d{4}-\d{2}-\d{2}$/, { message: 'Day must use yyyy-MM-dd.' })
  dayKey!: string;
}

export class NudgeDto {
  @IsString({ message: 'Recipient is required.' })
  @Length(1, 64, { message: 'Recipient is invalid.' })
  toUserId!: string;
}

export class ReactionDto {
  @IsEnum(ReactionType, { message: 'Choose a valid reaction.' })
  reaction!: ReactionType;
}
