-- Manual rollback for V2__add_created_at_indexes.sql.
-- Flyway Community has no undo, so run this by hand, then remove the V2 row from flyway_schema_history
-- (see README, "Rolling back a migration"). Not under src/main/resources, so Flyway never runs it.
DROP INDEX IF EXISTS ticket_created_at_idx;
DROP INDEX IF EXISTS comment_created_at_idx;
