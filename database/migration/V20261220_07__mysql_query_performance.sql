-- MySQL 8; apply once after inspecting SHOW INDEX. No rows or unique constraints removed.
-- major equality + good/id stable descending order; emotion in leaf covers count endpoints.
CREATE INDEX idx_comment_major_good ON user_comment(major,good DESC,id DESC,emotion);
-- Exact duplicate of PRIMARY(username); PRIMARY continues to enforce uniqueness/FK lookup.
DROP INDEX idx_username_unique ON user;
