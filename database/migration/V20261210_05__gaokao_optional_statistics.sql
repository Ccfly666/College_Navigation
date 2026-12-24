-- Executed once by import_gaokao.py under gaokao_schema_version 20261210_05.
-- Actual admissions counts only; planned enrollment must never populate admit_count.
ALTER TABLE gaokao_admission
 ADD COLUMN admit_count INT NULL,
 ADD COLUMN max_score DECIMAL(7,2) NULL,
 ADD COLUMN avg_score DECIMAL(7,2) NULL;
