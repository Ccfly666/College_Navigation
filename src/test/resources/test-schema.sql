DROP ALL OBJECTS;
CREATE TABLE province(id INT PRIMARY KEY,province_name VARCHAR(30) UNIQUE);
CREATE TABLE school(id INT PRIMARY KEY,school_name VARCHAR(100),school_level INT,school_province INT,school_icon VARCHAR(100),school_rank INT,school_type1 VARCHAR(30),school_type2 VARCHAR(30));
CREATE TABLE major(id INT PRIMARY KEY,major_name VARCHAR(100),type VARCHAR(50));
CREATE TABLE major_range(id INT PRIMARY KEY,option1 INT,option2 INT,option3 INT,option4 INT,option5 INT,option6 INT,option7 INT,option8 INT,option9 INT,option10 INT,option11 INT,option12 INT);
CREATE TABLE school_to_province_score(id BIGINT AUTO_INCREMENT PRIMARY KEY,school_id INT,major_id INT,province_id INT,data_year INT,since_minscore INT,since_minrank INT,literature_minscore INT,literature_minrank INT,
 admission_track VARCHAR(16) GENERATED ALWAYS AS(CASE WHEN since_minscore<0 OR literature_minscore<0 OR since_minscore>900 OR literature_minscore>900 OR since_minrank<0 OR literature_minrank<0 OR data_year<2000 OR data_year>2100 THEN 'INVALID' WHEN since_minscore>0 AND literature_minscore=0 THEN 'PHYSICS' WHEN literature_minscore>0 AND since_minscore=0 THEN 'HISTORY' ELSE 'UNKNOWN' END),min_score INT GENERATED ALWAYS AS(CASE WHEN since_minscore>0 THEN since_minscore ELSE literature_minscore END));
CREATE INDEX idx_admission_province_track_score ON school_to_province_score(province_id,admission_track,min_score,id);
CREATE TABLE gaokao_school_profile(school_id INT PRIMARY KEY,national_school_code VARCHAR(20),city VARCHAR(64),education_level VARCHAR(16),ownership VARCHAR(32),is_985 BOOLEAN,is_211 BOOLEAN,is_double_first_class BOOLEAN,source_url VARCHAR(512),source_revision VARCHAR(64));
CREATE TABLE school_major(id BIGINT AUTO_INCREMENT PRIMARY KEY,relation_key CHAR(64) UNIQUE,school_id INT,major_id INT,admission_name VARCHAR(512),department VARCHAR(128),notes TEXT,source_url VARCHAR(512));
CREATE TABLE gaokao_admission(id BIGINT AUTO_INCREMENT PRIMARY KEY,record_key CHAR(64) UNIQUE,school_major_id BIGINT,school_id INT,major_id INT,province_id INT,data_year INT,admission_track VARCHAR(16),batch VARCHAR(128),major_group VARCHAR(128),admission_school_code VARCHAR(32),admission_major_code VARCHAR(32),min_score INT,min_rank INT,subject_requirement VARCHAR(255),subject_mask INT,source_url VARCHAR(512),source_file VARCHAR(128),source_row INT,source_sha256 CHAR(64),dataset_version VARCHAR(64));
CREATE TABLE `user`(username VARCHAR(100) PRIMARY KEY,password VARCHAR(100),identify VARCHAR(30),status VARCHAR(30),time TIMESTAMP,v INT DEFAULT 0,money DECIMAL(14,2) DEFAULT 0,chance INT DEFAULT 5,sex VARCHAR(10),phone VARCHAR(30),email VARCHAR(100),src VARCHAR(100));
CREATE TABLE user_comment(id INT AUTO_INCREMENT PRIMARY KEY,username VARCHAR(100),identify VARCHAR(30),comment VARCHAR(200),emotion INT,good INT,bad INT,time VARCHAR(30),src VARCHAR(100),major VARCHAR(100));
CREATE TABLE goods(id INT AUTO_INCREMENT PRIMARY KEY,sku VARCHAR(36) DEFAULT RANDOM_UUID() UNIQUE,name VARCHAR(100),money DECIMAL(12,2),src VARCHAR(160),sold INT DEFAULT 0,resource INT CHECK(resource>=0),type VARCHAR(30),category VARCHAR(32),active INT DEFAULT 1,version INT DEFAULT 0);
CREATE VIEW book_data AS SELECT id,name,money,sold,resource,src,category,type FROM goods WHERE type='涔︾睄' AND active=1;
CREATE VIEW class_data AS SELECT id,name,money,sold,resource,src,category,type FROM goods WHERE type='璇剧▼' AND active=1;
CREATE TABLE shopcar(id INT AUTO_INCREMENT PRIMARY KEY,product_id INT NOT NULL,product_name VARCHAR(100),quantity INT CHECK(quantity BETWEEN 1 AND 999),owner VARCHAR(64),type VARCHAR(30),time TIMESTAMP,UNIQUE(owner,product_id),FOREIGN KEY(product_id) REFERENCES goods(id));
CREATE TABLE shop_order(
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,order_no VARCHAR(36) NOT NULL,owner VARCHAR(64) NOT NULL,
 request_key VARCHAR(80) NOT NULL,payload_hash VARCHAR(64) NOT NULL,status VARCHAR(16) NOT NULL,
 total_amount DECIMAL(14,2) NOT NULL,created_at DATETIME(3) NOT NULL,expires_at DATETIME(3) NOT NULL,
 paid_at DATETIME(3),closed_at DATETIME(3),payment_ref VARCHAR(64),close_reason VARCHAR(64),
 UNIQUE KEY uk_order_no(order_no),UNIQUE KEY uk_order_request(owner,request_key),
 KEY idx_order_owner_created(owner,created_at,id),KEY idx_order_timeout(status,expires_at,id),
 CONSTRAINT chk_order_status CHECK(status IN ('PENDING','PAID','CANCELLED','EXPIRED'))
);
CREATE TABLE shop_order_item(
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,order_id BIGINT NOT NULL,product_id INT NOT NULL,
 product_name VARCHAR(100) NOT NULL,sku VARCHAR(36) NOT NULL,unit_price DECIMAL(12,2) NOT NULL,
 quantity INT NOT NULL,line_amount DECIMAL(14,2) NOT NULL,
 UNIQUE KEY uk_order_product(order_id,product_id),CONSTRAINT fk_item_order FOREIGN KEY(order_id) REFERENCES shop_order(id),
 CONSTRAINT fk_item_product FOREIGN KEY(product_id) REFERENCES goods(id),CONSTRAINT chk_item_quantity CHECK(quantity>0)
);
CREATE TABLE backend_outbox(
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,event_type VARCHAR(32) NOT NULL,aggregate_key VARCHAR(128) NOT NULL,
 payload TEXT NOT NULL,status VARCHAR(16) NOT NULL DEFAULT 'NEW',attempts INT NOT NULL DEFAULT 0,
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),next_attempt_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 claimed_until DATETIME(3),sent_at DATETIME(3),last_error VARCHAR(255),
 KEY idx_outbox_pending(status,next_attempt_at,claimed_until,id)
);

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
