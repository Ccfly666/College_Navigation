-- Incremental migration, no backups or historical data deletion. MySQL 8.0.
ALTER TABLE `user` MODIFY COLUMN money DECIMAL(14,2) NOT NULL DEFAULT 0.00;
CREATE TABLE IF NOT EXISTS wallet_transaction (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 username VARCHAR(64) NOT NULL, transaction_type VARCHAR(24) NOT NULL,
 amount DECIMAL(14,2) NOT NULL, balance_before DECIMAL(14,2) NOT NULL, balance_after DECIMAL(14,2) NOT NULL,
 business_id VARCHAR(80), request_key VARCHAR(80) NOT NULL,
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3), note VARCHAR(200),
 UNIQUE KEY uk_wallet_request(username,transaction_type,request_key),
 KEY idx_wallet_user_id(username,id),
 CONSTRAINT chk_wallet_amount CHECK(amount>0),
 CONSTRAINT chk_wallet_type CHECK(transaction_type IN ('RECHARGE','ORDER_PAYMENT'))
);
CREATE TABLE IF NOT EXISTS comment_reaction (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, comment_id INT NOT NULL,
 username VARCHAR(64) NOT NULL, reaction_type INT NOT NULL,
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3), updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 UNIQUE KEY uk_comment_user(comment_id,username),
 CONSTRAINT chk_reaction CHECK(reaction_type IN (-1,1)),
 CONSTRAINT fk_reaction_comment FOREIGN KEY(comment_id) REFERENCES user_comment(id) ON DELETE CASCADE
);
