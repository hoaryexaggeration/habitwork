-- Phase 09 challenge, feed, reaction and nudge tables.
-- Additive only: existing Phase 08 tables and rows stay unchanged.

CREATE TYPE "ChallengeVisibility" AS ENUM ('PUBLIC', 'PRIVATE');
CREATE TYPE "ChallengeMemberRole" AS ENUM ('CREATOR', 'MEMBER');
CREATE TYPE "InviteStatus" AS ENUM ('PENDING', 'ACCEPTED', 'DECLINED', 'CANCELLED');
CREATE TYPE "ActivityType" AS ENUM ('CHALLENGE_CREATED', 'CHALLENGE_JOINED', 'CHECK_IN', 'STREAK_MILESTONE', 'NUDGE');
CREATE TYPE "ReactionType" AS ENUM ('THUMBS_UP', 'HEART', 'FLEX', 'CELEBRATE');

CREATE TABLE "challenges" (
    "id" UUID NOT NULL,
    "creator_id" UUID NOT NULL,
    "title" TEXT NOT NULL,
    "description" TEXT,
    "duration_days" INTEGER NOT NULL,
    "visibility" "ChallengeVisibility" NOT NULL,
    "start_day" VARCHAR(10) NOT NULL,
    "end_day" VARCHAR(10) NOT NULL,
    "created_at" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMP(3) NOT NULL,

    CONSTRAINT "challenges_pkey" PRIMARY KEY ("id")
);

CREATE TABLE "challenge_members" (
    "id" UUID NOT NULL,
    "challenge_id" UUID NOT NULL,
    "user_id" UUID NOT NULL,
    "role" "ChallengeMemberRole" NOT NULL DEFAULT 'MEMBER',
    "joined_day" VARCHAR(10) NOT NULL,
    "created_at" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "challenge_members_pkey" PRIMARY KEY ("id")
);

CREATE TABLE "challenge_invites" (
    "id" UUID NOT NULL,
    "challenge_id" UUID NOT NULL,
    "from_user_id" UUID NOT NULL,
    "to_user_id" UUID NOT NULL,
    "status" "InviteStatus" NOT NULL DEFAULT 'PENDING',
    "created_at" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "responded_at" TIMESTAMP(3),

    CONSTRAINT "challenge_invites_pkey" PRIMARY KEY ("id")
);

CREATE TABLE "challenge_check_ins" (
    "id" UUID NOT NULL,
    "challenge_id" UUID NOT NULL,
    "user_id" UUID NOT NULL,
    "day_key" VARCHAR(10) NOT NULL,
    "created_at" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "challenge_check_ins_pkey" PRIMARY KEY ("id")
);

CREATE TABLE "activity_events" (
    "id" UUID NOT NULL,
    "actor_id" UUID NOT NULL,
    "challenge_id" UUID NOT NULL,
    "type" "ActivityType" NOT NULL,
    "day_key" VARCHAR(10),
    "streak_days" INTEGER,
    "target_user_id" UUID,
    "dedupe_key" TEXT,
    "created_at" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "activity_events_pkey" PRIMARY KEY ("id")
);

CREATE TABLE "event_reactions" (
    "id" UUID NOT NULL,
    "event_id" UUID NOT NULL,
    "user_id" UUID NOT NULL,
    "reaction" "ReactionType" NOT NULL,
    "created_at" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "event_reactions_pkey" PRIMARY KEY ("id")
);

CREATE TABLE "nudges" (
    "id" UUID NOT NULL,
    "challenge_id" UUID NOT NULL,
    "from_user_id" UUID NOT NULL,
    "to_user_id" UUID NOT NULL,
    "day_key" VARCHAR(10) NOT NULL,
    "created_at" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "read_at" TIMESTAMP(3),

    CONSTRAINT "nudges_pkey" PRIMARY KEY ("id")
);

CREATE INDEX "challenges_creator_id_idx" ON "challenges"("creator_id");
CREATE INDEX "challenges_visibility_start_day_end_day_idx" ON "challenges"("visibility", "start_day", "end_day");

CREATE UNIQUE INDEX "challenge_members_challenge_id_user_id_key" ON "challenge_members"("challenge_id", "user_id");
CREATE INDEX "challenge_members_user_id_idx" ON "challenge_members"("user_id");

CREATE INDEX "challenge_invites_to_user_id_status_idx" ON "challenge_invites"("to_user_id", "status");
CREATE INDEX "challenge_invites_challenge_id_to_user_id_status_idx" ON "challenge_invites"("challenge_id", "to_user_id", "status");

CREATE UNIQUE INDEX "challenge_check_ins_challenge_id_user_id_day_key_key" ON "challenge_check_ins"("challenge_id", "user_id", "day_key");
CREATE INDEX "challenge_check_ins_challenge_id_day_key_idx" ON "challenge_check_ins"("challenge_id", "day_key");

CREATE UNIQUE INDEX "activity_events_dedupe_key_key" ON "activity_events"("dedupe_key");
CREATE INDEX "activity_events_challenge_id_created_at_idx" ON "activity_events"("challenge_id", "created_at");
CREATE INDEX "activity_events_actor_id_created_at_idx" ON "activity_events"("actor_id", "created_at");

CREATE UNIQUE INDEX "event_reactions_event_id_user_id_key" ON "event_reactions"("event_id", "user_id");
CREATE INDEX "event_reactions_user_id_idx" ON "event_reactions"("user_id");

CREATE UNIQUE INDEX "nudges_challenge_id_from_user_id_to_user_id_day_key_key" ON "nudges"("challenge_id", "from_user_id", "to_user_id", "day_key");
CREATE INDEX "nudges_to_user_id_read_at_idx" ON "nudges"("to_user_id", "read_at");

ALTER TABLE "challenges" ADD CONSTRAINT "challenges_creator_id_fkey" FOREIGN KEY ("creator_id") REFERENCES "users"("id") ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE "challenge_members" ADD CONSTRAINT "challenge_members_challenge_id_fkey" FOREIGN KEY ("challenge_id") REFERENCES "challenges"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "challenge_members" ADD CONSTRAINT "challenge_members_user_id_fkey" FOREIGN KEY ("user_id") REFERENCES "users"("id") ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE "challenge_invites" ADD CONSTRAINT "challenge_invites_challenge_id_fkey" FOREIGN KEY ("challenge_id") REFERENCES "challenges"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "challenge_invites" ADD CONSTRAINT "challenge_invites_from_user_id_fkey" FOREIGN KEY ("from_user_id") REFERENCES "users"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "challenge_invites" ADD CONSTRAINT "challenge_invites_to_user_id_fkey" FOREIGN KEY ("to_user_id") REFERENCES "users"("id") ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE "challenge_check_ins" ADD CONSTRAINT "challenge_check_ins_challenge_id_fkey" FOREIGN KEY ("challenge_id") REFERENCES "challenges"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "challenge_check_ins" ADD CONSTRAINT "challenge_check_ins_user_id_fkey" FOREIGN KEY ("user_id") REFERENCES "users"("id") ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE "activity_events" ADD CONSTRAINT "activity_events_actor_id_fkey" FOREIGN KEY ("actor_id") REFERENCES "users"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "activity_events" ADD CONSTRAINT "activity_events_challenge_id_fkey" FOREIGN KEY ("challenge_id") REFERENCES "challenges"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "activity_events" ADD CONSTRAINT "activity_events_target_user_id_fkey" FOREIGN KEY ("target_user_id") REFERENCES "users"("id") ON DELETE SET NULL ON UPDATE CASCADE;

ALTER TABLE "event_reactions" ADD CONSTRAINT "event_reactions_event_id_fkey" FOREIGN KEY ("event_id") REFERENCES "activity_events"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "event_reactions" ADD CONSTRAINT "event_reactions_user_id_fkey" FOREIGN KEY ("user_id") REFERENCES "users"("id") ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE "nudges" ADD CONSTRAINT "nudges_challenge_id_fkey" FOREIGN KEY ("challenge_id") REFERENCES "challenges"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "nudges" ADD CONSTRAINT "nudges_from_user_id_fkey" FOREIGN KEY ("from_user_id") REFERENCES "users"("id") ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE "nudges" ADD CONSTRAINT "nudges_to_user_id_fkey" FOREIGN KEY ("to_user_id") REFERENCES "users"("id") ON DELETE CASCADE ON UPDATE CASCADE;
