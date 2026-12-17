-- Reverses V3__users_and_message_owner.sql. All accounts and message ownership are lost.
DROP INDEX IF EXISTS comment_owner_username_idx;
ALTER TABLE comment DROP COLUMN IF EXISTS owner_username;
DROP TABLE IF EXISTS app_user;
