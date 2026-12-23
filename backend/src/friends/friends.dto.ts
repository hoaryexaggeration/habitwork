import { Transform } from 'class-transformer';
import { IsOptional, IsString, Matches, MaxLength } from 'class-validator';

const trimLower = ({ value }: { value: unknown }) =>
  typeof value === 'string' ? value.trim().toLowerCase() : value;

export class SendRequestDto {
  @IsOptional()
  @Transform(trimLower)
  @IsString({ message: 'Username is required.' })
  @Matches(/^[a-z0-9_]{3,20}$/, { message: 'Enter a valid username.' })
  username?: string;

  @IsOptional()
  @IsString({ message: 'User id must be text.' })
  @MaxLength(64, { message: 'User id is invalid.' })
  userId?: string;
}
