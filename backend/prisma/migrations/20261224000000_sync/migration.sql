-- Phase 10 sync idempotency fields on the cloud backup snapshot.
-- Additive only: existing backup rows and all other tables stay unchanged.

ALTER TABLE "backup_snapshots" ADD COLUMN "last_idempotency_key" TEXT;
ALTER TABLE "backup_snapshots" ADD COLUMN "last_idempotency_sha256" TEXT;
