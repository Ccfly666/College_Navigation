-- V20261208_02: MySQL 8.0; stop application writers; back up before applying.
-- Conflicting business keys are preserved. Only exact duplicates/invalid rows are quarantined.
CREATE TABLE admission_before_backend_v2 LIKE school_to_province_score;
INSERT INTO admission_before_backend_v2 SELECT * FROM school_to_province_score;
CREATE TABLE goods_before_backend_v2 LIKE goods;
INSERT INTO goods_before_backend_v2 SELECT * FROM goods;
CREATE TABLE shopcar_before_backend_v2 LIKE shopcar;
INSERT INTO shopcar_before_backend_v2 SELECT * FROM shopcar;
ALTER TABLE school_to_province_score ADD COLUMN id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY FIRST;
CREATE TABLE admission_quarantine LIKE school_to_province_score;
ALTER TABLE admission_quarantine ADD COLUMN reason VARCHAR(64) NOT NULL;
INSERT INTO admission_quarantine SELECT r.*, 'EXACT_DUPLICATE' FROM school_to_province_score r JOIN
 (SELECT id,ROW_NUMBER() OVER(PARTITION BY school_id,province_id,major_id,since_minscore,since_minrank,literature_minscore,literature_minrank,data_year ORDER BY id) rn FROM school_to_province_score) d ON r.id=d.id WHERE d.rn>1;
DELETE r FROM school_to_province_score r JOIN admission_quarantine q ON r.id=q.id;
INSERT INTO admission_quarantine SELECT r.*, 'ORPHAN_REFERENCE' FROM school_to_province_score r
 LEFT JOIN school s ON s.id=r.school_id LEFT JOIN major m ON m.id=r.major_id LEFT JOIN province p ON p.id=r.province_id
 WHERE s.id IS NULL OR m.id IS NULL OR p.id IS NULL;
DELETE r FROM school_to_province_score r JOIN admission_quarantine q ON r.id=q.id;
ALTER TABLE school_to_province_score
 ADD COLUMN admission_track VARCHAR(16) GENERATED ALWAYS AS (CASE WHEN since_minscore<0 OR literature_minscore<0 OR since_minscore>900 OR literature_minscore>900 OR since_minrank<0 OR literature_minrank<0 OR data_year<2000 OR data_year>2100 THEN 'INVALID' WHEN since_minscore>0 AND literature_minscore=0 THEN 'PHYSICS' WHEN literature_minscore>0 AND since_minscore=0 THEN 'HISTORY' ELSE 'UNKNOWN' END) STORED,
 ADD COLUMN min_score INT GENERATED ALWAYS AS (CASE WHEN since_minscore>0 THEN since_minscore ELSE literature_minscore END) STORED,
 ADD UNIQUE KEY uk_admission_exact(school_id,province_id,major_id,data_year,since_minscore,since_minrank,literature_minscore,literature_minrank),
 ADD KEY idx_admission_province_track_score(province_id,admission_track,min_score,id),
 ADD KEY idx_admission_school_province(school_id,province_id,admission_track,min_score),
 ADD CONSTRAINT fk_admission_school FOREIGN KEY(school_id) REFERENCES school(id),
 ADD CONSTRAINT fk_admission_major FOREIGN KEY(major_id) REFERENCES major(id),
 ADD CONSTRAINT fk_admission_province FOREIGN KEY(province_id) REFERENCES province(id);
CREATE TABLE admission_data_issue(admission_id BIGINT NOT NULL,issue_type VARCHAR(64) NOT NULL,detail VARCHAR(255),PRIMARY KEY(admission_id,issue_type));
INSERT INTO admission_data_issue SELECT r.id,'AMBIGUOUS_BUSINESS_KEY','Distinct score variants preserved; admission batch/source needs verification'
 FROM school_to_province_score r JOIN (SELECT school_id,major_id,province_id,data_year FROM school_to_province_score GROUP BY school_id,major_id,province_id,data_year HAVING COUNT(*)>1) d
 ON r.school_id=d.school_id AND r.major_id=d.major_id AND r.province_id=d.province_id AND r.data_year=d.data_year;
INSERT INTO admission_data_issue SELECT id,'UNSUPPORTED_OR_INVALID_SCORE','Preserved for verification; excluded from PHYSICS/HISTORY query tracks' FROM school_to_province_score WHERE admission_track IN ('INVALID','UNKNOWN');
CREATE UNIQUE INDEX uk_province_name ON province(province_name);
CREATE INDEX idx_school_region_level ON school(school_province,school_level,id);
ALTER TABLE goods MODIFY name VARCHAR(100) NOT NULL, MODIFY src VARCHAR(160) NOT NULL, MODIFY category VARCHAR(32) NOT NULL, MODIFY money DECIMAL(12,2) NOT NULL,
 ADD COLUMN sku VARCHAR(36), ADD COLUMN active TINYINT NOT NULL DEFAULT 1, ADD COLUMN version INT NOT NULL DEFAULT 0;
UPDATE goods SET sku=CONCAT('CN-',id);
ALTER TABLE goods MODIFY sku VARCHAR(36) NOT NULL, ADD UNIQUE KEY uk_goods_sku(sku), ADD KEY idx_goods_type_category(type,category,active,id),
 ADD CONSTRAINT chk_goods_stock CHECK(resource>=0), ADD CONSTRAINT chk_goods_price CHECK(money>=0);
-- Goods is canonical. Preserve the two previous stores and expose read-only compatibility views.
RENAME TABLE book_data TO book_data_before_backend_v2,class_data TO class_data_before_backend_v2;
CREATE VIEW book_data AS SELECT id,name,sold,resource,money,src,category,type FROM goods WHERE type='书籍' AND active=1;
CREATE VIEW class_data AS SELECT id,name,sold,resource,money,src,category,type FROM goods WHERE type='课程' AND active=1;
ALTER TABLE shopcar ADD COLUMN product_id INT;
UPDATE shopcar c JOIN (SELECT name,type,MIN(id) id FROM goods GROUP BY name,type HAVING COUNT(*)=1) g ON g.name=c.product_name AND g.type=c.type SET c.product_id=g.id;
CREATE TABLE cart_quarantine LIKE shopcar;
ALTER TABLE cart_quarantine ADD COLUMN reason VARCHAR(64) NOT NULL;
INSERT INTO cart_quarantine SELECT c.*,'UNRESOLVED_PRODUCT_OR_INVALID_QUANTITY' FROM shopcar c WHERE product_id IS NULL OR quantity<1 OR quantity>999;
DELETE c FROM shopcar c JOIN cart_quarantine q ON c.id=q.id;
UPDATE shopcar c JOIN (SELECT owner,product_id,MIN(id) keep_id,SUM(quantity) total FROM shopcar GROUP BY owner,product_id) d ON c.id=d.keep_id SET c.quantity=LEAST(999,d.total);
DELETE c FROM shopcar c JOIN (SELECT owner,product_id,MIN(id) keep_id FROM shopcar GROUP BY owner,product_id) d ON c.owner=d.owner AND c.product_id=d.product_id WHERE c.id<>d.keep_id;
ALTER TABLE shopcar MODIFY product_id INT NOT NULL, ADD UNIQUE KEY uk_cart_owner_product(owner,product_id),
 ADD CONSTRAINT fk_cart_product FOREIGN KEY(product_id) REFERENCES goods(id), ADD CONSTRAINT chk_cart_quantity CHECK(quantity BETWEEN 1 AND 999);
CREATE TABLE shop_order(
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,order_no VARCHAR(36) NOT NULL,owner VARCHAR(64) NOT NULL,
 request_key VARCHAR(80) NOT NULL,payload_hash VARCHAR(64) NOT NULL,status VARCHAR(16) NOT NULL,
 total_amount DECIMAL(14,2) NOT NULL,created_at DATETIME(3) NOT NULL,expires_at DATETIME(3) NOT NULL,
 paid_at DATETIME(3),closed_at DATETIME(3),payment_ref VARCHAR(64),close_reason VARCHAR(64),
 UNIQUE KEY uk_order_no(order_no),UNIQUE KEY uk_order_request(owner,request_key),
 KEY idx_order_owner_created(owner,created_at,id),KEY idx_order_timeout(status,expires_at,id),
 CONSTRAINT chk_order_status CHECK(status IN ('PENDING','PAID','CANCELLED','EXPIRED'))
) ENGINE=InnoDB;
CREATE TABLE shop_order_item(
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,order_id BIGINT NOT NULL,product_id INT NOT NULL,
 product_name VARCHAR(100) NOT NULL,sku VARCHAR(36) NOT NULL,unit_price DECIMAL(12,2) NOT NULL,
 quantity INT NOT NULL,line_amount DECIMAL(14,2) NOT NULL,
 UNIQUE KEY uk_order_product(order_id,product_id),CONSTRAINT fk_item_order FOREIGN KEY(order_id) REFERENCES shop_order(id),
 CONSTRAINT fk_item_product FOREIGN KEY(product_id) REFERENCES goods(id),CONSTRAINT chk_item_quantity CHECK(quantity>0)
) ENGINE=InnoDB;
CREATE TABLE backend_outbox(
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,event_type VARCHAR(32) NOT NULL,aggregate_key VARCHAR(128) NOT NULL,
 payload TEXT NOT NULL,status VARCHAR(16) NOT NULL DEFAULT 'NEW',attempts INT NOT NULL DEFAULT 0,
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),next_attempt_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 claimed_until DATETIME(3),sent_at DATETIME(3),last_error VARCHAR(255),
 KEY idx_outbox_pending(status,next_attempt_at,claimed_until,id)
) ENGINE=InnoDB;
CREATE TABLE backend_schema_version(version VARCHAR(64) PRIMARY KEY,applied_at DATETIME NOT NULL);
INSERT INTO backend_schema_version VALUES('20261208_02',CURRENT_TIMESTAMP);
ANALYZE TABLE school_to_province_score,school,major,major_range,province,goods,shopcar;
