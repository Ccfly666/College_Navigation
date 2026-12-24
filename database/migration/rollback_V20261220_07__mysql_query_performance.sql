-- Reverse the index change (inspect current names first; MySQL DDL auto-commits).
CREATE UNIQUE INDEX idx_username_unique ON user(username);
DROP INDEX idx_comment_major_good ON user_comment;
-- Java/Mapper rollback: restore original SQL/cart implementation recorded in
-- reports/mysql-performance/audit-before.json; no database row rollback is required.
