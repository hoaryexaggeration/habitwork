import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  Param,
  Post,
} from '@nestjs/common';
import { CurrentUserId } from '../common/current-user.decorator';
import { FriendsService } from './friends.service';
import { SendRequestDto } from './friends.dto';

@Controller('friends')
export class FriendsController {
  constructor(private readonly friends: FriendsService) {}

  @Get()
  list(@CurrentUserId() userId: string) {
    return this.friends.listFriends(userId);
  }

  @Get('requests')
  requests(@CurrentUserId() userId: string) {
    return this.friends.listRequests(userId);
  }

  @Post('requests')
  send(@CurrentUserId() userId: string, @Body() dto: SendRequestDto) {
    return this.friends.send(userId, dto);
  }

  @Post('requests/:id/accept')
  @HttpCode(200)
  accept(@CurrentUserId() userId: string, @Param('id') id: string) {
    return this.friends.accept(userId, id);
  }

  @Post('requests/:id/reject')
  @HttpCode(200)
  reject(@CurrentUserId() userId: string, @Param('id') id: string) {
    return this.friends.reject(userId, id);
  }

  @Delete('requests/:id')
  @HttpCode(204)
  async cancel(@CurrentUserId() userId: string, @Param('id') id: string) {
    await this.friends.cancel(userId, id);
  }

  @Delete(':userId')
  @HttpCode(204)
  async remove(@CurrentUserId() userId: string, @Param('userId') otherId: string) {
    await this.friends.removeFriend(userId, otherId);
  }
}
