import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  Param,
  Post,
  Put,
  Query,
} from '@nestjs/common';
import { CurrentUserId } from '../common/current-user.decorator';
import { FeedService } from './feed.service';
import { ReactionDto } from './challenges.dto';

@Controller()
export class FeedController {
  constructor(private readonly feed: FeedService) {}

  @Get('feed')
  listFeed(
    @CurrentUserId() userId: string,
    @Query('limit') limit?: string,
    @Query('before') before?: string,
  ) {
    return this.feed.listFeed(userId, limit, before);
  }

  @Put('feed/:eventId/reaction')
  react(
    @CurrentUserId() userId: string,
    @Param('eventId') eventId: string,
    @Body() dto: ReactionDto,
  ) {
    return this.feed.react(userId, eventId, dto);
  }

  @Delete('feed/:eventId/reaction')
  @HttpCode(204)
  async removeReaction(@CurrentUserId() userId: string, @Param('eventId') eventId: string) {
    await this.feed.removeReaction(userId, eventId);
  }

  @Get('nudges')
  listNudges(@CurrentUserId() userId: string) {
    return this.feed.listNudges(userId);
  }

  @Post('nudges/read-all')
  @HttpCode(204)
  async readAll(@CurrentUserId() userId: string) {
    await this.feed.markAllNudgesRead(userId);
  }

  @Post('nudges/:id/read')
  @HttpCode(200)
  markRead(@CurrentUserId() userId: string, @Param('id') id: string) {
    return this.feed.markNudgeRead(userId, id);
  }
}
