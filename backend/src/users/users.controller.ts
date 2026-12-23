import {
  Body,
  Controller,
  Delete,
  Get,
  HttpCode,
  Param,
  Patch,
  Post,
  Query,
} from '@nestjs/common';
import { CurrentUserId } from '../common/current-user.decorator';
import { UsersService } from './users.service';
import {
  BlockDto,
  DeleteMeDto,
  ReportDto,
  UpdateMeDto,
  UpdatePrivacyDto,
} from './users.dto';

@Controller()
export class UsersController {
  constructor(private readonly users: UsersService) {}

  @Get('me')
  me(@CurrentUserId() userId: string) {
    return this.users.getMe(userId);
  }

  @Patch('me')
  updateMe(@CurrentUserId() userId: string, @Body() dto: UpdateMeDto) {
    return this.users.updateMe(userId, dto);
  }

  @Get('me/privacy')
  getPrivacy(@CurrentUserId() userId: string) {
    return this.users.getPrivacy(userId);
  }

  @Patch('me/privacy')
  updatePrivacy(@CurrentUserId() userId: string, @Body() dto: UpdatePrivacyDto) {
    return this.users.updatePrivacy(userId, dto);
  }

  @Delete('me')
  @HttpCode(204)
  async deleteMe(@CurrentUserId() userId: string, @Body() dto: DeleteMeDto) {
    await this.users.deleteMe(userId, dto);
  }

  @Get('users/search')
  search(@CurrentUserId() userId: string, @Query('q') q?: string) {
    return this.users.search(userId, q);
  }

  @Get('users/:username')
  getUser(@CurrentUserId() userId: string, @Param('username') username: string) {
    return this.users.getUser(userId, username);
  }

  @Get('blocks')
  listBlocks(@CurrentUserId() userId: string) {
    return this.users.listBlocks(userId);
  }

  @Post('blocks')
  block(@CurrentUserId() userId: string, @Body() dto: BlockDto) {
    return this.users.block(userId, dto);
  }

  @Delete('blocks/:userId')
  @HttpCode(204)
  async unblock(@CurrentUserId() userId: string, @Param('userId') targetId: string) {
    await this.users.unblock(userId, targetId);
  }

  @Post('reports')
  report(@CurrentUserId() userId: string, @Body() dto: ReportDto) {
    return this.users.report(userId, dto);
  }
}
