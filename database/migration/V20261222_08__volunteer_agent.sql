CREATE TABLE IF NOT EXISTS ai_session (
 id VARCHAR(36) PRIMARY KEY,
 owner VARCHAR(100) NOT NULL,
 title VARCHAR(100) NOT NULL,
 created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 demo BOOLEAN NOT NULL DEFAULT FALSE,
 INDEX idx_ai_owner_time(owner,updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS ai_message (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 session_id VARCHAR(36) NOT NULL,
 request_id VARCHAR(36) NOT NULL,
 role VARCHAR(12) NOT NULL,
 content TEXT NOT NULL,
 artifacts MEDIUMTEXT,
 state_json MEDIUMTEXT,
 preview_id VARCHAR(36) UNIQUE,
 saved_plan_id BIGINT,
 created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 UNIQUE KEY uk_ai_turn_role(session_id,request_id,role),
 INDEX idx_ai_message_session(session_id,id),
 FOREIGN KEY (session_id) REFERENCES ai_session(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS ai_user_memory (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 owner VARCHAR(100) NOT NULL,
 dimension_name VARCHAR(24) NOT NULL,
 preference_mode VARCHAR(10) NOT NULL,
 preference_json TEXT NOT NULL,
 demo BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 UNIQUE KEY uk_ai_memory(owner,dimension_name,preference_mode)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS ai_knowledge_document (
 id VARCHAR(64) PRIMARY KEY,
 admission_year SMALLINT NOT NULL,
 province VARCHAR(32) NOT NULL,
 school VARCHAR(120) NOT NULL,
 category VARCHAR(32) NOT NULL,
 title VARCHAR(255) NOT NULL,
 source_url VARCHAR(600) NOT NULL,
 source_type VARCHAR(32) NOT NULL,
 published_at VARCHAR(24) NOT NULL,
 content MEDIUMTEXT NOT NULL,
 source_digest CHAR(64) NOT NULL,
 INDEX idx_ai_document_scope(admission_year,province,school)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS ai_knowledge_chunk (
 id VARCHAR(80) PRIMARY KEY,
 document_id VARCHAR(64) NOT NULL,
 section_title VARCHAR(120) NOT NULL,
 content TEXT NOT NULL,
 embedding_model VARCHAR(150) NOT NULL,
 embedding MEDIUMBLOB NOT NULL,
 FOREIGN KEY (document_id) REFERENCES ai_knowledge_document(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS ai_tool_call_log (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 session_id VARCHAR(36) NOT NULL,
 request_id VARCHAR(36) NOT NULL,
 tool_name VARCHAR(50) NOT NULL,
 outcome VARCHAR(16) NOT NULL,
 elapsed_ms INT NOT NULL,
 created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 INDEX idx_ai_tool_request(session_id,request_id),
 FOREIGN KEY (session_id) REFERENCES ai_session(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

