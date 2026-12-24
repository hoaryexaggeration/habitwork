import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  Param,
  Post,
  Query,
} from '@nestjs/common';
import { CurrentUserId } from '../common/current-user.decorator';
import { ChallengesService } from './challenges.service';
import {
  CheckInDto,
  CreateChallengeDto,
  InviteChallengeDto,
  NudgeDto,
} from './challenges.dto';

@Controller('challenges')
export class ChallengesController {
  constructor(private readonly challenges: ChallengesService) {}

  @Post()
  create(@CurrentUserId() userId: string, @Body() dto: CreateChallengeDto) {
    return this.challenges.create(userId, dto);
  }

  @Get('mine')
  listMine(@CurrentUserId() userId: string) {
    return this.challenges.listMine(userId);
  }

  @Get('discover')
  discover(@CurrentUserId() userId: string, @Query('q') q?: string) {
    return this.challenges.discover(userId, q);
  }

  @Get('invites')
  invites(@CurrentUserId() userId: string) {
    return this.challenges.listInvites(userId);
  }

  @Post('invites/:id/accept')
  @HttpCode(200)
  acceptInvite(@CurrentUserId() userId: string, @Param('id') id: string) {
    return this.challenges.acceptInvite(userId, id);
  }

  @Post('invites/:id/decline')
  @HttpCode(200)
  declineInvite(@CurrentUserId() userId: string, @Param('id') id: string) {
    return this.challenges.declineInvite(userId, id);
  }

  @Delete('invites/:id')
  @HttpCode(204)
  async cancelInvite(@CurrentUserId() userId: string, @Param('id') id: string) {
    await this.challenges.cancelInvite(userId, id);
  }

  @Get(':id')
  detail(@CurrentUserId() userId: string, @Param('id') id: string) {
    return this.challenges.detailForUser(userId, id);
  }

  @Post(':id/join')
  @HttpCode(200)
  join(@CurrentUserId() userId: string, @Param('id') id: string) {
    return this.challenges.join(userId, id);
  }

  @Delete(':id/membership')
  @HttpCode(204)
  async leave(@CurrentUserId() userId: string, @Param('id') id: string) {
    await this.challenges.leave(userId, id);
  }

  @Delete(':id')
  @HttpCode(204)
  async remove(@CurrentUserId() userId: string, @Param('id') id: string) {
    await this.challenges.remove(userId, id);
  }

  @Post(':id/invites')
  invite(
    @CurrentUserId() userId: string,
    @Param('id') id: string,
    @Body() dto: InviteChallengeDto,
  ) {
    return this.challenges.invite(userId, id, dto);
  }

  @Post(':id/check-ins')
  @HttpCode(200)
  checkIn(
    @CurrentUserId() userId: string,
    @Param('id') id: string,
    @Body() dto: CheckInDto,
  ) {
    return this.challenges.checkIn(userId, id, dto);
  }

  @Post(':id/nudges')
  nudge(
    @CurrentUserId() userId: string,
    @Param('id') id: string,
    @Body() dto: NudgeDto,
  ) {
    return this.challenges.nudge(userId, id, dto);
  }
}
