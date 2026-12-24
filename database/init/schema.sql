-- MySQL dump 10.13  Distrib 8.0.32, for Win64 (x86_64)
--
-- Host: localhost    Database: college_navigation
-- ------------------------------------------------------
-- Server version	8.0.32

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `2014_2024yearstestnumb`
--

DROP TABLE IF EXISTS `2014_2024yearstestnumb`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `2014_2024yearstestnumb` (
  `year` varchar(10) NOT NULL COMMENT '年份',
  `numb` float NOT NULL COMMENT '人数(单位为:万)'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='2014_2025十年高考人数';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `2024_college_test_province_people`
--

DROP TABLE IF EXISTS `2024_college_test_province_people`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `2024_college_test_province_people` (
  `name` varchar(10) NOT NULL COMMENT '省份',
  `value` float NOT NULL COMMENT '人数（单位为：万人）'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='2024年高考各省人数';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `access`
--

DROP TABLE IF EXISTS `access`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `access` (
  `id` int NOT NULL AUTO_INCREMENT,
  `username` varchar(255) NOT NULL,
  `time` datetime NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=51 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `admission_before_backend_v2`
--

DROP TABLE IF EXISTS `admission_before_backend_v2`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `admission_before_backend_v2` (
  `school_id` int NOT NULL COMMENT '学校id',
  `province_id` int NOT NULL COMMENT '省份id',
  `major_id` int NOT NULL COMMENT '专业id',
  `since_minscore` int NOT NULL COMMENT '理科录取最低分',
  `since_minrank` int NOT NULL COMMENT '理科录取最低位次',
  `literature_minscore` int NOT NULL COMMENT '文科录取最低分',
  `literature_minrank` int NOT NULL COMMENT '文科录取最低位次',
  `data_year` int NOT NULL COMMENT '年份'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `admission_data_issue`
--

DROP TABLE IF EXISTS `admission_data_issue`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `admission_data_issue` (
  `admission_id` bigint NOT NULL,
  `issue_type` varchar(64) NOT NULL,
  `detail` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`admission_id`,`issue_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `admission_quarantine`
--

DROP TABLE IF EXISTS `admission_quarantine`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `admission_quarantine` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `school_id` int NOT NULL COMMENT '学校id',
  `province_id` int NOT NULL COMMENT '省份id',
  `major_id` int NOT NULL COMMENT '专业id',
  `since_minscore` int NOT NULL COMMENT '理科录取最低分',
  `since_minrank` int NOT NULL COMMENT '理科录取最低位次',
  `literature_minscore` int NOT NULL COMMENT '文科录取最低分',
  `literature_minrank` int NOT NULL COMMENT '文科录取最低位次',
  `data_year` int NOT NULL COMMENT '年份',
  `reason` varchar(64) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=5035 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `ai_knowledge_chunk`
--

DROP TABLE IF EXISTS `ai_knowledge_chunk`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_knowledge_chunk` (
  `id` varchar(80) NOT NULL,
  `document_id` varchar(64) NOT NULL,
  `section_title` varchar(120) NOT NULL,
  `content` text NOT NULL,
  `embedding_model` varchar(150) NOT NULL,
  `embedding` mediumblob NOT NULL,
  PRIMARY KEY (`id`),
  KEY `document_id` (`document_id`),
  CONSTRAINT `ai_knowledge_chunk_ibfk_1` FOREIGN KEY (`document_id`) REFERENCES `ai_knowledge_document` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `ai_knowledge_document`
--

DROP TABLE IF EXISTS `ai_knowledge_document`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_knowledge_document` (
  `id` varchar(64) NOT NULL,
  `admission_year` smallint NOT NULL,
  `province` varchar(32) NOT NULL,
  `school` varchar(120) NOT NULL,
  `category` varchar(32) NOT NULL,
  `title` varchar(255) NOT NULL,
  `source_url` varchar(600) NOT NULL,
  `source_type` varchar(32) NOT NULL,
  `published_at` varchar(24) NOT NULL,
  `content` mediumtext NOT NULL,
  `source_digest` char(64) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_ai_document_scope` (`admission_year`,`province`,`school`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `ai_message`
--

DROP TABLE IF EXISTS `ai_message`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_message` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `session_id` varchar(36) NOT NULL,
  `request_id` varchar(36) NOT NULL,
  `role` varchar(12) NOT NULL,
  `content` text NOT NULL,
  `artifacts` mediumtext,
  `state_json` mediumtext,
  `preview_id` varchar(36) DEFAULT NULL,
  `saved_plan_id` bigint DEFAULT NULL,
  `created_at` timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ai_turn_role` (`session_id`,`request_id`,`role`),
  UNIQUE KEY `preview_id` (`preview_id`),
  KEY `idx_ai_message_session` (`session_id`,`id`),
  CONSTRAINT `ai_message_ibfk_1` FOREIGN KEY (`session_id`) REFERENCES `ai_session` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=19 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `ai_session`
--

DROP TABLE IF EXISTS `ai_session`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_session` (
  `id` varchar(36) NOT NULL,
  `owner` varchar(100) NOT NULL,
  `title` varchar(100) NOT NULL,
  `created_at` timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `demo` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_ai_owner_time` (`owner`,`updated_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `ai_tool_call_log`
--

DROP TABLE IF EXISTS `ai_tool_call_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_tool_call_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `session_id` varchar(36) NOT NULL,
  `request_id` varchar(36) NOT NULL,
  `tool_name` varchar(50) NOT NULL,
  `outcome` varchar(16) NOT NULL,
  `elapsed_ms` int NOT NULL,
  `created_at` timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_ai_tool_request` (`session_id`,`request_id`),
  CONSTRAINT `ai_tool_call_log_ibfk_1` FOREIGN KEY (`session_id`) REFERENCES `ai_session` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `ai_user_memory`
--

DROP TABLE IF EXISTS `ai_user_memory`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_user_memory` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `owner` varchar(100) NOT NULL,
  `dimension_name` varchar(24) NOT NULL,
  `preference_mode` varchar(10) NOT NULL,
  `preference_json` text NOT NULL,
  `demo` tinyint(1) NOT NULL DEFAULT '0',
  `updated_at` timestamp(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ai_memory` (`owner`,`dimension_name`,`preference_mode`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `aibehavior`
--

DROP TABLE IF EXISTS `aibehavior`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `aibehavior` (
  `id` int NOT NULL AUTO_INCREMENT,
  `username` varchar(255) NOT NULL,
  `content` text NOT NULL,
  `time` datetime NOT NULL,
  `success` tinyint(1) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=36 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `backend_outbox`
--

DROP TABLE IF EXISTS `backend_outbox`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `backend_outbox` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `event_type` varchar(32) NOT NULL,
  `aggregate_key` varchar(128) NOT NULL,
  `payload` text NOT NULL,
  `status` varchar(16) NOT NULL DEFAULT 'NEW',
  `attempts` int NOT NULL DEFAULT '0',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `next_attempt_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `claimed_until` datetime(3) DEFAULT NULL,
  `sent_at` datetime(3) DEFAULT NULL,
  `last_error` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_outbox_pending` (`status`,`next_attempt_at`,`claimed_until`,`id`)
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `backend_schema_version`
--

DROP TABLE IF EXISTS `backend_schema_version`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `backend_schema_version` (
  `version` varchar(64) NOT NULL,
  `applied_at` datetime NOT NULL,
  PRIMARY KEY (`version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Temporary view structure for view `book_data`
--

DROP TABLE IF EXISTS `book_data`;
/*!50001 DROP VIEW IF EXISTS `book_data`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `book_data` AS SELECT 
 1 AS `id`,
 1 AS `name`,
 1 AS `sold`,
 1 AS `resource`,
 1 AS `money`,
 1 AS `src`,
 1 AS `category`,
 1 AS `type`*/;
SET character_set_client = @saved_cs_client;

--
-- Table structure for table `book_data_before_backend_v2`
--

DROP TABLE IF EXISTS `book_data_before_backend_v2`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `book_data_before_backend_v2` (
  `id` int NOT NULL COMMENT 'id',
  `name` varchar(20) NOT NULL COMMENT '书名',
  `sold` int NOT NULL COMMENT '已售',
  `resource` int NOT NULL COMMENT '库存',
  `money` float NOT NULL COMMENT '金额',
  `src` varchar(20) NOT NULL COMMENT '图片路径',
  `category` varchar(10) NOT NULL COMMENT '类别',
  `type` varchar(30) DEFAULT '书籍'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='书籍专区';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `candidate_profile`
--

DROP TABLE IF EXISTS `candidate_profile`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `candidate_profile` (
  `owner` varchar(100) NOT NULL,
  `profile_json` longtext NOT NULL,
  `assessment_json` longtext,
  `assessment_at` timestamp NULL DEFAULT NULL,
  `version` bigint NOT NULL DEFAULT '1',
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`owner`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `cart_quarantine`
--

DROP TABLE IF EXISTS `cart_quarantine`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `cart_quarantine` (
  `id` int NOT NULL AUTO_INCREMENT,
  `product_name` varchar(50) NOT NULL,
  `quantity` int NOT NULL,
  `owner` varchar(50) NOT NULL,
  `type` varchar(50) NOT NULL,
  `time` datetime NOT NULL,
  `product_id` int DEFAULT NULL,
  `reason` varchar(64) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Temporary view structure for view `class_data`
--

DROP TABLE IF EXISTS `class_data`;
/*!50001 DROP VIEW IF EXISTS `class_data`*/;
SET @saved_cs_client     = @@character_set_client;
/*!50503 SET character_set_client = utf8mb4 */;
/*!50001 CREATE VIEW `class_data` AS SELECT 
 1 AS `id`,
 1 AS `name`,
 1 AS `sold`,
 1 AS `resource`,
 1 AS `money`,
 1 AS `src`,
 1 AS `category`,
 1 AS `type`*/;
SET character_set_client = @saved_cs_client;

--
-- Table structure for table `class_data_before_backend_v2`
--

DROP TABLE IF EXISTS `class_data_before_backend_v2`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `class_data_before_backend_v2` (
  `id` int NOT NULL COMMENT 'id',
  `name` varchar(20) NOT NULL COMMENT '课程名',
  `sold` int NOT NULL COMMENT '已报名人数',
  `resource` int NOT NULL COMMENT '可报名人数',
  `money` float NOT NULL COMMENT '金额',
  `src` varchar(20) NOT NULL COMMENT '图片路径',
  `category` varchar(10) NOT NULL COMMENT '类别',
  `type` varchar(30) DEFAULT '书籍'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='书籍专区';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `comment_reaction`
--

DROP TABLE IF EXISTS `comment_reaction`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `comment_reaction` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `comment_id` int NOT NULL,
  `username` varchar(64) NOT NULL,
  `reaction_type` int NOT NULL,
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `updated_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_comment_user` (`comment_id`,`username`),
  CONSTRAINT `fk_reaction_comment` FOREIGN KEY (`comment_id`) REFERENCES `user_comment` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_reaction` CHECK ((`reaction_type` in (-(1),1)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `gaokao_admission`
--

DROP TABLE IF EXISTS `gaokao_admission`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `gaokao_admission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `record_key` char(64) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
  `school_major_id` bigint NOT NULL,
  `school_id` int NOT NULL,
  `major_id` int NOT NULL,
  `province_id` int NOT NULL,
  `data_year` int NOT NULL,
  `admission_track` varchar(16) NOT NULL,
  `batch` varchar(128) NOT NULL,
  `major_group` varchar(128) NOT NULL,
  `admission_school_code` varchar(32) DEFAULT NULL,
  `admission_major_code` varchar(32) DEFAULT NULL,
  `min_score` int NOT NULL,
  `min_rank` int DEFAULT NULL,
  `subject_requirement` varchar(255) NOT NULL,
  `subject_mask` int NOT NULL,
  `source_url` varchar(512) NOT NULL,
  `source_file` varchar(128) NOT NULL,
  `source_row` int NOT NULL,
  `source_sha256` char(64) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
  `dataset_version` varchar(64) NOT NULL,
  `admit_count` int DEFAULT NULL,
  `max_score` decimal(7,2) DEFAULT NULL,
  `avg_score` decimal(7,2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `record_key` (`record_key`),
  KEY `idx_gaokao_query` (`province_id`,`admission_track`,`data_year`,`min_score`,`id`),
  KEY `idx_gaokao_school` (`school_id`,`province_id`,`admission_track`,`min_score`),
  KEY `school_major_id` (`school_major_id`,`school_id`,`major_id`),
  CONSTRAINT `gaokao_admission_ibfk_1` FOREIGN KEY (`school_major_id`, `school_id`, `major_id`) REFERENCES `school_major` (`id`, `school_id`, `major_id`),
  CONSTRAINT `gaokao_admission_ibfk_2` FOREIGN KEY (`province_id`) REFERENCES `province` (`id`),
  CONSTRAINT `gaokao_admission_chk_1` CHECK ((`data_year` in (2025,2026))),
  CONSTRAINT `gaokao_admission_chk_2` CHECK ((`admission_track` in (_utf8mb4'PHYSICS',_utf8mb4'HISTORY'))),
  CONSTRAINT `gaokao_admission_chk_3` CHECK ((`min_score` between 100 and 750)),
  CONSTRAINT `gaokao_admission_chk_4` CHECK ((`min_rank` > 0)),
  CONSTRAINT `gaokao_admission_chk_5` CHECK ((`subject_mask` between 1 and 4095)),
  CONSTRAINT `gaokao_admission_chk_6` CHECK ((((`admission_track` = _utf8mb4'PHYSICS') and (`subject_mask` < 64)) or ((`admission_track` = _utf8mb4'HISTORY') and ((`subject_mask` % 64) = 0))))
) ENGINE=InnoDB AUTO_INCREMENT=34458 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `gaokao_schema_version`
--

DROP TABLE IF EXISTS `gaokao_schema_version`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `gaokao_schema_version` (
  `version` varchar(32) NOT NULL,
  `applied_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `gaokao_school_profile`
--

DROP TABLE IF EXISTS `gaokao_school_profile`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `gaokao_school_profile` (
  `school_id` int NOT NULL,
  `national_school_code` varchar(20) DEFAULT NULL,
  `city` varchar(64) DEFAULT NULL,
  `education_level` varchar(16) NOT NULL,
  `ownership` varchar(32) NOT NULL,
  `is_985` tinyint(1) NOT NULL,
  `is_211` tinyint(1) NOT NULL,
  `is_double_first_class` tinyint(1) NOT NULL,
  `source_url` varchar(512) NOT NULL,
  `source_revision` varchar(64) NOT NULL,
  PRIMARY KEY (`school_id`),
  CONSTRAINT `gaokao_school_profile_ibfk_1` FOREIGN KEY (`school_id`) REFERENCES `school` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `goods`
--

DROP TABLE IF EXISTS `goods`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `goods` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT 'id',
  `name` varchar(100) NOT NULL,
  `sold` int NOT NULL COMMENT '已售',
  `resource` int NOT NULL COMMENT '库存',
  `money` decimal(12,2) NOT NULL,
  `src` varchar(160) NOT NULL,
  `type` varchar(30) NOT NULL COMMENT '类别',
  `category` varchar(32) NOT NULL,
  `sku` varchar(36) NOT NULL,
  `active` tinyint NOT NULL DEFAULT '1',
  `version` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_goods_sku` (`sku`),
  KEY `idx_goods_type_category` (`type`,`category`,`active`,`id`),
  CONSTRAINT `chk_goods_price` CHECK ((`money` >= 0)),
  CONSTRAINT `chk_goods_stock` CHECK ((`resource` >= 0))
) ENGINE=InnoDB AUTO_INCREMENT=389 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `goods_before_backend_v2`
--

DROP TABLE IF EXISTS `goods_before_backend_v2`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `goods_before_backend_v2` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT 'id',
  `name` varchar(20) NOT NULL COMMENT '商品名',
  `sold` int NOT NULL COMMENT '已售',
  `resource` int NOT NULL COMMENT '库存',
  `money` float NOT NULL COMMENT '金额',
  `src` varchar(20) NOT NULL COMMENT '图片路径',
  `type` varchar(30) NOT NULL COMMENT '类别',
  `category` varchar(10) NOT NULL COMMENT '范畴',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=321 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `major`
--

DROP TABLE IF EXISTS `major`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `major` (
  `id` int NOT NULL COMMENT '专业id',
  `major_name` varchar(512) NOT NULL,
  `type` varchar(50) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='专业表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `major_can_select_rate`
--

DROP TABLE IF EXISTS `major_can_select_rate`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `major_can_select_rate` (
  `name` varchar(10) NOT NULL COMMENT '专业',
  `value` float NOT NULL COMMENT '占比'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='新高考各科目可选专业占比';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `major_interest_mapping`
--

DROP TABLE IF EXISTS `major_interest_mapping`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `major_interest_mapping` (
  `major_id` int NOT NULL,
  `category` varchar(100) DEFAULT NULL,
  `interest_codes` varchar(20) DEFAULT NULL,
  `aliases` longtext,
  `basis` varchar(255) NOT NULL,
  `mapping_version` varchar(40) NOT NULL,
  PRIMARY KEY (`major_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `major_range`
--

DROP TABLE IF EXISTS `major_range`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `major_range` (
  `id` int NOT NULL COMMENT '专业id',
  `option1` int NOT NULL COMMENT '物化生',
  `option2` int NOT NULL COMMENT '物化政',
  `option3` int NOT NULL COMMENT '物化历',
  `option4` int NOT NULL COMMENT '物生政',
  `option5` int NOT NULL COMMENT '物生历',
  `option6` int NOT NULL COMMENT '物地政',
  `option7` int NOT NULL COMMENT '物地历',
  `option8` int NOT NULL COMMENT '史化生',
  `option9` int NOT NULL COMMENT '史化政',
  `option10` int NOT NULL COMMENT '史生政',
  `option11` int NOT NULL COMMENT '史生历',
  `option12` int NOT NULL COMMENT '史地政',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `major_select_rate`
--

DROP TABLE IF EXISTS `major_select_rate`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `major_select_rate` (
  `name` varchar(10) NOT NULL COMMENT '专业',
  `value` float NOT NULL COMMENT '占比'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='新高考选科占比';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `newtest_score321`
--

DROP TABLE IF EXISTS `newtest_score321`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `newtest_score321` (
  `year` varchar(10) NOT NULL COMMENT '年份',
  `province` varchar(10) NOT NULL COMMENT '省份',
  `physicalscore` float NOT NULL COMMENT '物理主科分数线',
  `historyscore` float NOT NULL COMMENT '历史主科分数线'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='新高考3+2+1本科线';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `newtest_score33`
--

DROP TABLE IF EXISTS `newtest_score33`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `newtest_score33` (
  `year` varchar(10) NOT NULL COMMENT '年份',
  `province` varchar(10) NOT NULL COMMENT '省份',
  `score` float NOT NULL COMMENT '分数'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='新高考3+3本科线';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `oldtestscore`
--

DROP TABLE IF EXISTS `oldtestscore`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `oldtestscore` (
  `province` varchar(10) NOT NULL COMMENT '省份',
  `year` varchar(10) NOT NULL COMMENT '年份',
  `science1` int NOT NULL COMMENT '理科一批',
  `science2` int NOT NULL COMMENT '理科二批',
  `liberal1` int NOT NULL COMMENT '文科一批',
  `liberal2` int NOT NULL COMMENT '文科二批'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='各省旧高考近四年分数线';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `province`
--

DROP TABLE IF EXISTS `province`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `province` (
  `id` int NOT NULL COMMENT '省份id',
  `province_name` varchar(15) NOT NULL COMMENT '省份名称',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_province_name` (`province_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='省份表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `questionbehavior`
--

DROP TABLE IF EXISTS `questionbehavior`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `questionbehavior` (
  `id` int NOT NULL AUTO_INCREMENT,
  `username` varchar(255) NOT NULL,
  `result` text NOT NULL,
  `time` datetime NOT NULL,
  `success` tinyint(1) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=21 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `recharge_request`
--

DROP TABLE IF EXISTS `recharge_request`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `recharge_request` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `owner` varchar(100) NOT NULL,
  `request_key` varchar(80) NOT NULL,
  `amount` decimal(14,2) NOT NULL,
  `channel` varchar(12) NOT NULL,
  `status` varchar(16) NOT NULL DEFAULT 'PENDING',
  `reviewed_by` varchar(100) DEFAULT NULL,
  `reviewed_at` timestamp NULL DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_recharge_request` (`owner`,`request_key`),
  KEY `idx_recharge_status` (`status`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `school`
--

DROP TABLE IF EXISTS `school`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `school` (
  `id` int NOT NULL COMMENT '学校id',
  `school_name` varchar(128) NOT NULL,
  `school_level` int NOT NULL COMMENT '学习等级',
  `school_province` varchar(10) NOT NULL COMMENT '学校所属地区',
  `school_icon` varchar(128) NOT NULL,
  `school_rank` int NOT NULL COMMENT '学校排名',
  `school_type1` varchar(15) DEFAULT NULL COMMENT '学校建立类型',
  `school_type2` varchar(15) DEFAULT NULL COMMENT '学校学科类型',
  PRIMARY KEY (`id`),
  KEY `idx_school_region_level` (`school_province`,`school_level`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `school_major`
--

DROP TABLE IF EXISTS `school_major`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `school_major` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `relation_key` char(64) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL,
  `school_id` int NOT NULL,
  `major_id` int NOT NULL,
  `admission_name` varchar(512) NOT NULL,
  `department` varchar(128) DEFAULT NULL,
  `notes` text NOT NULL,
  `source_url` varchar(512) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `relation_key` (`relation_key`),
  UNIQUE KEY `uk_school_major_identity` (`id`,`school_id`,`major_id`),
  KEY `school_id` (`school_id`),
  KEY `major_id` (`major_id`),
  CONSTRAINT `school_major_ibfk_1` FOREIGN KEY (`school_id`) REFERENCES `school` (`id`),
  CONSTRAINT `school_major_ibfk_2` FOREIGN KEY (`major_id`) REFERENCES `major` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=20440 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `school_to_province_score`
--

DROP TABLE IF EXISTS `school_to_province_score`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `school_to_province_score` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `school_id` int NOT NULL COMMENT '学校id',
  `province_id` int NOT NULL COMMENT '省份id',
  `major_id` int NOT NULL COMMENT '专业id',
  `since_minscore` int NOT NULL COMMENT '理科录取最低分',
  `since_minrank` int NOT NULL COMMENT '理科录取最低位次',
  `literature_minscore` int NOT NULL COMMENT '文科录取最低分',
  `literature_minrank` int NOT NULL COMMENT '文科录取最低位次',
  `data_year` int NOT NULL COMMENT '年份',
  `admission_track` varchar(16) GENERATED ALWAYS AS ((case when ((`since_minscore` < 0) or (`literature_minscore` < 0) or (`since_minscore` > 900) or (`literature_minscore` > 900) or (`since_minrank` < 0) or (`literature_minrank` < 0) or (`data_year` < 2000) or (`data_year` > 2100)) then _utf8mb4'INVALID' when ((`since_minscore` > 0) and (`literature_minscore` = 0)) then _utf8mb4'PHYSICS' when ((`literature_minscore` > 0) and (`since_minscore` = 0)) then _utf8mb4'HISTORY' else _utf8mb4'UNKNOWN' end)) STORED,
  `min_score` int GENERATED ALWAYS AS ((case when (`since_minscore` > 0) then `since_minscore` else `literature_minscore` end)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_admission_exact` (`school_id`,`province_id`,`major_id`,`data_year`,`since_minscore`,`since_minrank`,`literature_minscore`,`literature_minrank`),
  KEY `idx_admission_province_track_score` (`province_id`,`admission_track`,`min_score`,`id`),
  KEY `idx_admission_school_province` (`school_id`,`province_id`,`admission_track`,`min_score`),
  KEY `fk_admission_major` (`major_id`),
  CONSTRAINT `fk_admission_major` FOREIGN KEY (`major_id`) REFERENCES `major` (`id`),
  CONSTRAINT `fk_admission_province` FOREIGN KEY (`province_id`) REFERENCES `province` (`id`),
  CONSTRAINT `fk_admission_school` FOREIGN KEY (`school_id`) REFERENCES `school` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=5037 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `shop_order`
--

DROP TABLE IF EXISTS `shop_order`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `shop_order` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_no` varchar(36) NOT NULL,
  `owner` varchar(64) NOT NULL,
  `request_key` varchar(80) NOT NULL,
  `payload_hash` varchar(64) NOT NULL,
  `status` varchar(16) NOT NULL,
  `total_amount` decimal(14,2) NOT NULL,
  `created_at` datetime(3) NOT NULL,
  `expires_at` datetime(3) NOT NULL,
  `paid_at` datetime(3) DEFAULT NULL,
  `closed_at` datetime(3) DEFAULT NULL,
  `payment_ref` varchar(64) DEFAULT NULL,
  `close_reason` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  UNIQUE KEY `uk_order_request` (`owner`,`request_key`),
  KEY `idx_order_owner_created` (`owner`,`created_at`,`id`),
  KEY `idx_order_timeout` (`status`,`expires_at`,`id`),
  CONSTRAINT `chk_order_status` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'PAID',_utf8mb4'CANCELLED',_utf8mb4'EXPIRED')))
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `shop_order_item`
--

DROP TABLE IF EXISTS `shop_order_item`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `shop_order_item` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_id` bigint NOT NULL,
  `product_id` int NOT NULL,
  `product_name` varchar(100) NOT NULL,
  `sku` varchar(36) NOT NULL,
  `unit_price` decimal(12,2) NOT NULL,
  `quantity` int NOT NULL,
  `line_amount` decimal(14,2) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_product` (`order_id`,`product_id`),
  KEY `fk_item_product` (`product_id`),
  CONSTRAINT `fk_item_order` FOREIGN KEY (`order_id`) REFERENCES `shop_order` (`id`),
  CONSTRAINT `fk_item_product` FOREIGN KEY (`product_id`) REFERENCES `goods` (`id`),
  CONSTRAINT `chk_item_quantity` CHECK ((`quantity` > 0))
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `shopcar`
--

DROP TABLE IF EXISTS `shopcar`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `shopcar` (
  `id` int NOT NULL AUTO_INCREMENT,
  `product_name` varchar(50) NOT NULL,
  `quantity` int NOT NULL,
  `owner` varchar(50) NOT NULL,
  `type` varchar(50) NOT NULL,
  `time` datetime NOT NULL,
  `product_id` int NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_cart_owner_product` (`owner`,`product_id`),
  KEY `fk_cart_product` (`product_id`),
  CONSTRAINT `fk_cart_product` FOREIGN KEY (`product_id`) REFERENCES `goods` (`id`),
  CONSTRAINT `chk_cart_quantity` CHECK ((`quantity` between 1 and 999))
) ENGINE=InnoDB AUTO_INCREMENT=33 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `shopcar_before_backend_v2`
--

DROP TABLE IF EXISTS `shopcar_before_backend_v2`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `shopcar_before_backend_v2` (
  `id` int NOT NULL AUTO_INCREMENT,
  `product_name` varchar(50) NOT NULL,
  `quantity` int NOT NULL,
  `owner` varchar(50) NOT NULL,
  `type` varchar(50) NOT NULL,
  `time` datetime NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=28 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `user`
--

DROP TABLE IF EXISTS `user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user` (
  `username` varchar(10) NOT NULL COMMENT '用户名',
  `password` varchar(100) NOT NULL,
  `v` int NOT NULL DEFAULT '0' COMMENT '是否为VIP（0：不是，1：是）',
  `money` decimal(14,2) NOT NULL DEFAULT '0.00',
  `chance` int NOT NULL COMMENT 'AI问答次数',
  `identify` varchar(10) NOT NULL COMMENT '身份',
  `sex` varchar(10) NOT NULL COMMENT '性别',
  `phone` varchar(20) NOT NULL COMMENT '电话',
  `email` varchar(20) NOT NULL COMMENT '邮箱',
  `src` varchar(50) NOT NULL COMMENT '头像',
  `time` date NOT NULL COMMENT '时间',
  `status` varchar(20) NOT NULL DEFAULT '正常',
  PRIMARY KEY (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `user_comment`
--

DROP TABLE IF EXISTS `user_comment`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_comment` (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '评论id',
  `username` varchar(20) NOT NULL COMMENT '姓名',
  `identify` varchar(10) NOT NULL COMMENT '身份',
  `comment` varchar(200) NOT NULL COMMENT '评论内容',
  `emotion` int NOT NULL COMMENT '情绪',
  `good` int NOT NULL COMMENT '点赞量',
  `bad` int NOT NULL COMMENT '踩评量',
  `time` varchar(20) NOT NULL COMMENT '时间',
  `src` varchar(20) NOT NULL COMMENT '头像路径',
  `major` varchar(20) NOT NULL COMMENT '评价的专业',
  PRIMARY KEY (`id`),
  KEY `idx_comment_major_good` (`major`,`good` DESC,`id` DESC,`emotion`)
) ENGINE=InnoDB AUTO_INCREMENT=215 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户评价';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `user_favorite`
--

DROP TABLE IF EXISTS `user_favorite`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_favorite` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `owner` varchar(100) NOT NULL,
  `object_type` varchar(20) NOT NULL,
  `object_id` bigint NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_favorite` (`owner`,`object_type`,`object_id`)
) ENGINE=InnoDB AUTO_INCREMENT=31 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `user_search_history`
--

DROP TABLE IF EXISTS `user_search_history`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `user_search_history` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `owner` varchar(100) NOT NULL,
  `request_key` varchar(80) NOT NULL,
  `event_json` longtext NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_search_request` (`owner`,`request_key`),
  KEY `idx_search_owner_time` (`owner`,`created_at`)
) ENGINE=InnoDB AUTO_INCREMENT=41 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `userbehavior`
--

DROP TABLE IF EXISTS `userbehavior`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `userbehavior` (
  `id` int NOT NULL AUTO_INCREMENT,
  `selectone` varchar(50) NOT NULL,
  `selecttwo` varchar(50) NOT NULL,
  `selectthree` varchar(50) NOT NULL,
  `selectfour` varchar(50) NOT NULL,
  `selectfive` varchar(50) NOT NULL,
  `staytime` int DEFAULT '0',
  `user` varchar(50) NOT NULL,
  `time` datetime NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=316 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `userlike`
--

DROP TABLE IF EXISTS `userlike`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `userlike` (
  `id` int NOT NULL AUTO_INCREMENT,
  `user` varchar(50) NOT NULL,
  `like_select` varchar(50) NOT NULL,
  `likemajor` varchar(500) NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=32 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `volunteer_plan`
--

DROP TABLE IF EXISTS `volunteer_plan`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `volunteer_plan` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `owner` varchar(100) NOT NULL,
  `name` varchar(100) NOT NULL,
  `snapshot_json` longtext NOT NULL,
  `excluded_json` longtext NOT NULL,
  `version` bigint NOT NULL DEFAULT '1',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_plan_owner` (`owner`,`updated_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `volunteer_plan_item`
--

DROP TABLE IF EXISTS `volunteer_plan_item`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `volunteer_plan_item` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `plan_id` bigint NOT NULL,
  `admission_id` bigint NOT NULL,
  `position_num` int NOT NULL,
  `item_json` longtext NOT NULL,
  `locked` tinyint(1) NOT NULL DEFAULT '0',
  `manual_item` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_plan_record` (`plan_id`,`admission_id`),
  UNIQUE KEY `uk_plan_position` (`plan_id`,`position_num`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `wallet_transaction`
--

DROP TABLE IF EXISTS `wallet_transaction`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `wallet_transaction` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(64) NOT NULL,
  `transaction_type` varchar(24) NOT NULL,
  `amount` decimal(14,2) NOT NULL,
  `balance_before` decimal(14,2) NOT NULL,
  `balance_after` decimal(14,2) NOT NULL,
  `business_id` varchar(80) DEFAULT NULL,
  `request_key` varchar(80) NOT NULL,
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  `note` varchar(200) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_wallet_request` (`username`,`transaction_type`,`request_key`),
  KEY `idx_wallet_user_id` (`username`,`id`),
  CONSTRAINT `chk_wallet_amount` CHECK ((`amount` > 0)),
  CONSTRAINT `chk_wallet_type` CHECK ((`transaction_type` in (_utf8mb4'RECHARGE',_utf8mb4'ORDER_PAYMENT')))
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping events for database 'college_navigation'
--

--
-- Dumping routines for database 'college_navigation'
--

--
-- Final view structure for view `book_data`
--

/*!50001 DROP VIEW IF EXISTS `book_data`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `book_data` AS select `goods`.`id` AS `id`,`goods`.`name` AS `name`,`goods`.`sold` AS `sold`,`goods`.`resource` AS `resource`,`goods`.`money` AS `money`,`goods`.`src` AS `src`,`goods`.`category` AS `category`,`goods`.`type` AS `type` from `goods` where ((`goods`.`type` = '书籍') and (`goods`.`active` = 1)) */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;

--
-- Final view structure for view `class_data`
--

/*!50001 DROP VIEW IF EXISTS `class_data`*/;
/*!50001 SET @saved_cs_client          = @@character_set_client */;
/*!50001 SET @saved_cs_results         = @@character_set_results */;
/*!50001 SET @saved_col_connection     = @@collation_connection */;
/*!50001 SET character_set_client      = utf8mb4 */;
/*!50001 SET character_set_results     = utf8mb4 */;
/*!50001 SET collation_connection      = utf8mb4_0900_ai_ci */;
/*!50001 CREATE ALGORITHM=UNDEFINED */
/*!50013 DEFINER=`root`@`localhost` SQL SECURITY DEFINER */
/*!50001 VIEW `class_data` AS select `goods`.`id` AS `id`,`goods`.`name` AS `name`,`goods`.`sold` AS `sold`,`goods`.`resource` AS `resource`,`goods`.`money` AS `money`,`goods`.`src` AS `src`,`goods`.`category` AS `category`,`goods`.`type` AS `type` from `goods` where ((`goods`.`type` = '课程') and (`goods`.`active` = 1)) */;
/*!50001 SET character_set_client      = @saved_cs_client */;
/*!50001 SET character_set_results     = @saved_cs_results */;
/*!50001 SET collation_connection      = @saved_col_connection */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-24 17:30:09
