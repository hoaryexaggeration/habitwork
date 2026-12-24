import { Module } from '@nestjs/common';
import { ChallengesController } from './challenges.controller';
import { ChallengesService } from './challenges.service';
import { FeedController } from './feed.controller';
import { FeedService } from './feed.service';

@Module({
  controllers: [ChallengesController, FeedController],
  providers: [ChallengesService, FeedService],
})
export class ChallengesModule {}
