-- Phase 09 cloud backup snapshot table.
-- Additive only: existing Phase 08 and Phase 09 social tables stay unchanged.

CREATE TABLE "backup_snapshots" (
    "user_id" UUID NOT NULL,
    "revision" INTEGER NOT NULL,
    "schema_version" INTEGER NOT NULL,
    "app_version" TEXT,
    "payload" BYTEA NOT NULL,
    "payload_sha256" TEXT NOT NULL,
    "size_bytes" INTEGER NOT NULL,
    "device_label" TEXT,
    "created_at" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMP(3) NOT NULL,

    CONSTRAINT "backup_snapshots_pkey" PRIMARY KEY ("user_id")
);

ALTER TABLE "backup_snapshots"
    ADD CONSTRAINT "backup_snapshots_user_id_fkey"
    FOREIGN KEY ("user_id") REFERENCES "users"("id")
    ON DELETE CASCADE ON UPDATE CASCADE;
