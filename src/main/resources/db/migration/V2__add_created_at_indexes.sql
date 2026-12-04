-- The message and lead list endpoints sort by created_at (newest first), so index it to keep paging fast as the tables grow.
CREATE INDEX comment_created_at_idx ON comment (created_at);
CREATE INDEX ticket_created_at_idx ON ticket (created_at);
