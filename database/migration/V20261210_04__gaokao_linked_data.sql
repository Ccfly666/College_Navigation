-- Explicit additive migration; invoked by scripts/import_gaokao.py, never at app startup.
-- Historical admissions and business tables are retained. No external IDs become PKs.
ALTER TABLE school MODIFY school_name VARCHAR(128) NOT NULL, MODIFY school_icon VARCHAR(128) NOT NULL;
ALTER TABLE major MODIFY major_name VARCHAR(512) NOT NULL;
CREATE TABLE IF NOT EXISTS gaokao_school_profile (
 school_id INT PRIMARY KEY, national_school_code VARCHAR(20), city VARCHAR(64), education_level VARCHAR(16) NOT NULL,
 ownership VARCHAR(32) NOT NULL, is_985 BOOLEAN NOT NULL, is_211 BOOLEAN NOT NULL, is_double_first_class BOOLEAN NOT NULL,
 source_url VARCHAR(512) NOT NULL, source_revision VARCHAR(64) NOT NULL,
 FOREIGN KEY(school_id) REFERENCES school(id)
);
CREATE TABLE IF NOT EXISTS school_major (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, relation_key CHAR(64) CHARACTER SET ascii NOT NULL UNIQUE,
 school_id INT NOT NULL, major_id INT NOT NULL, admission_name VARCHAR(512) NOT NULL, department VARCHAR(128),
 notes TEXT NOT NULL, source_url VARCHAR(512) NOT NULL,
 UNIQUE KEY uk_school_major_identity(id,school_id,major_id),
 FOREIGN KEY(school_id) REFERENCES school(id), FOREIGN KEY(major_id) REFERENCES major(id)
);
CREATE TABLE IF NOT EXISTS gaokao_admission (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, record_key CHAR(64) CHARACTER SET ascii NOT NULL UNIQUE,
 school_major_id BIGINT NOT NULL, school_id INT NOT NULL, major_id INT NOT NULL, province_id INT NOT NULL,
 data_year INT NOT NULL CHECK(data_year IN (2025,2026)), admission_track VARCHAR(16) NOT NULL CHECK(admission_track IN ('PHYSICS','HISTORY')),
 batch VARCHAR(128) NOT NULL, major_group VARCHAR(128) NOT NULL, admission_school_code VARCHAR(32), admission_major_code VARCHAR(32),
 min_score INT NOT NULL CHECK(min_score BETWEEN 100 AND 750), min_rank INT CHECK(min_rank>0),
 subject_requirement VARCHAR(255) NOT NULL, subject_mask INT NOT NULL CHECK(subject_mask BETWEEN 1 AND 4095),
 source_url VARCHAR(512) NOT NULL, source_file VARCHAR(128) NOT NULL, source_row INT NOT NULL,
 source_sha256 CHAR(64) CHARACTER SET ascii NOT NULL, dataset_version VARCHAR(64) NOT NULL,
 KEY idx_gaokao_query(province_id,admission_track,data_year,min_score,id),
 KEY idx_gaokao_school(school_id,province_id,admission_track,min_score),
 FOREIGN KEY(school_major_id,school_id,major_id) REFERENCES school_major(id,school_id,major_id),
 FOREIGN KEY(province_id) REFERENCES province(id),
 CHECK((admission_track='PHYSICS' AND subject_mask<64) OR (admission_track='HISTORY' AND MOD(subject_mask,64)=0))
);
