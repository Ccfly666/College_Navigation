
CREATE TABLE IF NOT EXISTS candidate_profile (
 owner VARCHAR(100) PRIMARY KEY,
 profile_json LONGTEXT NOT NULL,
 assessment_json LONGTEXT NULL,
 assessment_at TIMESTAMP NULL,
 version BIGINT NOT NULL DEFAULT 1,
 updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS major_interest_mapping (
 major_id INT PRIMARY KEY,
 category VARCHAR(100) NULL,
 interest_codes VARCHAR(20) NULL,
 aliases LONGTEXT NULL,
 basis VARCHAR(255) NOT NULL,
 mapping_version VARCHAR(40) NOT NULL
);
CREATE TABLE IF NOT EXISTS user_favorite (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner VARCHAR(100) NOT NULL,
 object_type VARCHAR(20) NOT NULL,
 object_id BIGINT NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uk_favorite(owner,object_type,object_id)
);
CREATE TABLE IF NOT EXISTS user_search_history (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner VARCHAR(100) NOT NULL,
 request_key VARCHAR(80) NOT NULL,
 event_json LONGTEXT NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uk_search_request(owner,request_key),
 KEY idx_search_owner_time(owner,created_at)
);
CREATE TABLE IF NOT EXISTS volunteer_plan (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner VARCHAR(100) NOT NULL,
 name VARCHAR(100) NOT NULL,
 snapshot_json LONGTEXT NOT NULL,
 excluded_json LONGTEXT NOT NULL,
 version BIGINT NOT NULL DEFAULT 1,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 KEY idx_plan_owner(owner,updated_at)
);
CREATE TABLE IF NOT EXISTS volunteer_plan_item (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 plan_id BIGINT NOT NULL,
 admission_id BIGINT NOT NULL,
 position_num INT NOT NULL,
 item_json LONGTEXT NOT NULL,
 locked BOOLEAN NOT NULL DEFAULT FALSE,
 manual_item BOOLEAN NOT NULL DEFAULT FALSE,
 UNIQUE KEY uk_plan_record(plan_id,admission_id),
 UNIQUE KEY uk_plan_position(plan_id,position_num)
);
CREATE TABLE IF NOT EXISTS recharge_request (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner VARCHAR(100) NOT NULL,
 request_key VARCHAR(80) NOT NULL,
 amount DECIMAL(14,2) NOT NULL,
 channel VARCHAR(12) NOT NULL,
 status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
 reviewed_by VARCHAR(100) NULL,
 reviewed_at TIMESTAMP NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uk_recharge_request(owner,request_key),
 KEY idx_recharge_status(status,created_at)
);
