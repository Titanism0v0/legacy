-- Versioned replacement for DatabaseInitializer DDL. Conditional statements make
-- the post-baseline migration safe for legacy databases with a partial schema.

CREATE TABLE IF NOT EXISTS `chat_session` (`id` BIGINT NOT NULL AUTO_INCREMENT, `user_a_id` BIGINT NULL, `user_b_id` BIGINT NULL, `last_message` VARCHAR(500) DEFAULT NULL, `last_time` DATETIME DEFAULT NULL, `unread_for_a` INT NOT NULL DEFAULT 0, `unread_for_b` INT NOT NULL DEFAULT 0, `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, `deleted` TINYINT NOT NULL DEFAULT 0, PRIMARY KEY (`id`), UNIQUE KEY `uk_user_pair` (`user_a_id`, `user_b_id`), KEY `idx_user_a_id` (`user_a_id`), KEY `idx_user_b_id` (`user_b_id`), KEY `idx_last_time` (`last_time`)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `chat_message` (`id` BIGINT NOT NULL AUTO_INCREMENT, `session_id` BIGINT NOT NULL, `from_user_id` BIGINT NOT NULL, `to_user_id` BIGINT NOT NULL, `content` TEXT NOT NULL, `content_type` VARCHAR(20) NOT NULL DEFAULT 'TEXT', `send_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, `read_flag` TINYINT NOT NULL DEFAULT 0, `deleted` TINYINT NOT NULL DEFAULT 0, PRIMARY KEY (`id`), KEY `idx_session_id` (`session_id`), KEY `idx_to_user_read` (`to_user_id`, `read_flag`), KEY `idx_send_time` (`send_time`)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `community_post` (`id` BIGINT NOT NULL AUTO_INCREMENT, `author_id` BIGINT NOT NULL, `author_role` VARCHAR(20) NOT NULL, `post_type` VARCHAR(20) NOT NULL, `title` VARCHAR(200) NOT NULL, `content` TEXT NOT NULL, `category_id` BIGINT NOT NULL, `content_mode` VARCHAR(20) NOT NULL DEFAULT 'STANDARD', `render_payload` TEXT NULL, `images` TEXT NULL, `cover_image` VARCHAR(500) NULL, `cover_template` VARCHAR(50) NULL, `status` VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED', `ai_score` DECIMAL(5,3) NULL, `risk_level` VARCHAR(20) NULL, `ai_reason` VARCHAR(500) NULL, `audit_remark` VARCHAR(500) NULL, `moderated_at` DATETIME NULL, `moderation_provider` VARCHAR(64) NULL, `moderation_model` VARCHAR(64) NULL, `comment_count` INT NOT NULL DEFAULT 0, `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, `deleted` TINYINT NOT NULL DEFAULT 0, PRIMARY KEY (`id`), KEY `idx_author_id` (`author_id`), KEY `idx_post_type` (`post_type`), KEY `idx_category_id` (`category_id`), KEY `idx_status` (`status`), KEY `idx_create_time` (`create_time`)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `community_comment` (`id` BIGINT NOT NULL AUTO_INCREMENT, `post_id` BIGINT NOT NULL, `author_id` BIGINT NOT NULL, `parent_id` BIGINT NULL DEFAULT 0, `reply_to_user_id` BIGINT NULL, `content` VARCHAR(1000) NOT NULL, `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, `deleted` TINYINT NOT NULL DEFAULT 0, PRIMARY KEY (`id`), KEY `idx_post_id` (`post_id`), KEY `idx_parent_id` (`parent_id`), KEY `idx_author_id` (`author_id`), KEY `idx_create_time` (`create_time`)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `order_evidence` (`id` BIGINT NOT NULL AUTO_INCREMENT, `order_id` BIGINT NOT NULL, `type` VARCHAR(20) NOT NULL, `urls` TEXT NULL, `note` TEXT NULL, `created_by` BIGINT NULL, `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, `deleted` TINYINT NOT NULL DEFAULT 0, PRIMARY KEY (`id`), KEY `idx_order_id` (`order_id`), KEY `idx_created_by` (`created_by`)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `after_sales_audit_log` (`id` BIGINT NOT NULL AUTO_INCREMENT, `after_sales_id` BIGINT NOT NULL, `order_id` BIGINT NOT NULL, `operator_role` VARCHAR(20) NOT NULL, `operator_id` BIGINT NULL, `action` VARCHAR(50) NOT NULL, `detail` VARCHAR(1000) NULL, `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (`id`), KEY `idx_after_sales_id` (`after_sales_id`), KEY `idx_order_id` (`order_id`), KEY `idx_create_time` (`create_time`)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `seller_review` (`id` BIGINT NOT NULL AUTO_INCREMENT, `order_id` BIGINT NOT NULL, `buyer_id` BIGINT NOT NULL, `seller_id` BIGINT NOT NULL, `rating` INT NOT NULL DEFAULT 5, `content` VARCHAR(500) NULL, `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, `deleted` TINYINT NOT NULL DEFAULT 0, PRIMARY KEY (`id`), KEY `idx_seller_id` (`seller_id`), KEY `idx_order_id` (`order_id`)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `payment_txn` (`id` BIGINT NOT NULL AUTO_INCREMENT, `order_id` BIGINT NOT NULL, `channel` VARCHAR(32) NOT NULL, `out_trade_no` VARCHAR(64) NOT NULL, `gateway_trade_no` VARCHAR(64) NULL, `amount` DECIMAL(10,2) NOT NULL, `currency` VARCHAR(10) NOT NULL DEFAULT 'CNY', `status` VARCHAR(32) NOT NULL, `qr_code_url` VARCHAR(2048) NULL, `expire_time` DATETIME NULL, `notify_raw` TEXT NULL, `notify_time` DATETIME NULL, `refund_status` VARCHAR(32) NULL, `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, `deleted` TINYINT NOT NULL DEFAULT 0, PRIMARY KEY (`id`), UNIQUE KEY `uk_out_trade_no` (`out_trade_no`), KEY `idx_order_id` (`order_id`), KEY `idx_status` (`status`), KEY `idx_notify_time` (`notify_time`)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `exchange_rate` (`id` BIGINT NOT NULL AUTO_INCREMENT, `currency` VARCHAR(10) NOT NULL, `rate_to_cny` DECIMAL(16,6) NOT NULL, `source` VARCHAR(32) NOT NULL DEFAULT 'MANUAL', `quote_date` DATE NULL, `fetch_time` DATETIME NULL, `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE', `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, `deleted` TINYINT NOT NULL DEFAULT 0, PRIMARY KEY (`id`), UNIQUE KEY `uk_currency` (`currency`), KEY `idx_quote_date` (`quote_date`), KEY `idx_fetch_time` (`fetch_time`)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `chat_session` ADD COLUMN `user_a_id` BIGINT NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'chat_session' AND column_name = 'user_a_id');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `chat_session` ADD COLUMN `user_b_id` BIGINT NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'chat_session' AND column_name = 'user_b_id');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `chat_session` ADD COLUMN `unread_for_a` INT NOT NULL DEFAULT 0', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'chat_session' AND column_name = 'unread_for_a');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `chat_session` ADD COLUMN `unread_for_b` INT NOT NULL DEFAULT 0', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'chat_session' AND column_name = 'unread_for_b');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `community_post` ADD COLUMN `content_mode` VARCHAR(20) NOT NULL DEFAULT ''STANDARD''', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'community_post' AND column_name = 'content_mode');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `community_post` ADD COLUMN `render_payload` TEXT NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'community_post' AND column_name = 'render_payload');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `community_post` ADD COLUMN `cover_image` VARCHAR(500) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'community_post' AND column_name = 'cover_image');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `community_post` ADD COLUMN `cover_template` VARCHAR(50) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'community_post' AND column_name = 'cover_template');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `community_post` ADD COLUMN `ai_score` DECIMAL(5,3) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'community_post' AND column_name = 'ai_score');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `community_post` ADD COLUMN `risk_level` VARCHAR(20) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'community_post' AND column_name = 'risk_level');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `community_post` ADD COLUMN `ai_reason` VARCHAR(500) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'community_post' AND column_name = 'ai_reason');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `community_post` ADD COLUMN `audit_remark` VARCHAR(500) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'community_post' AND column_name = 'audit_remark');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `community_post` ADD COLUMN `moderated_at` DATETIME NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'community_post' AND column_name = 'moderated_at');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `community_post` ADD COLUMN `moderation_provider` VARCHAR(64) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'community_post' AND column_name = 'moderation_provider');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `community_post` ADD COLUMN `moderation_model` VARCHAR(64) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'community_post' AND column_name = 'moderation_model');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `community_post` ADD COLUMN `comment_count` INT NOT NULL DEFAULT 0', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'community_post' AND column_name = 'comment_count');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `payment_txn` ADD COLUMN `currency` VARCHAR(10) NOT NULL DEFAULT ''CNY''', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'payment_txn' AND column_name = 'currency');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `exchange_rate` ADD COLUMN `rate_to_cny` DECIMAL(16,6) NOT NULL DEFAULT 1.000000', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'exchange_rate' AND column_name = 'rate_to_cny');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `exchange_rate` ADD COLUMN `source` VARCHAR(32) NOT NULL DEFAULT ''MANUAL''', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'exchange_rate' AND column_name = 'source');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `exchange_rate` ADD COLUMN `quote_date` DATE NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'exchange_rate' AND column_name = 'quote_date');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `exchange_rate` ADD COLUMN `fetch_time` DATETIME NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'exchange_rate' AND column_name = 'fetch_time');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `exchange_rate` ADD COLUMN `status` VARCHAR(32) NOT NULL DEFAULT ''ACTIVE''', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'exchange_rate' AND column_name = 'status');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `category` ADD COLUMN `cbec_enabled` TINYINT NOT NULL DEFAULT 1', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'category' AND column_name = 'cbec_enabled');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `category` ADD COLUMN `import_vat_rate` DECIMAL(8,4) NOT NULL DEFAULT 0.1300', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'category' AND column_name = 'import_vat_rate');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `category` ADD COLUMN `consumption_tax_rate` DECIMAL(8,4) NOT NULL DEFAULT 0.0000', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'category' AND column_name = 'consumption_tax_rate');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `category` ADD COLUMN `general_tariff_rate` DECIMAL(8,4) NOT NULL DEFAULT 0.1000', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'category' AND column_name = 'general_tariff_rate');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `category` ADD COLUMN `tax_rule_note` VARCHAR(500) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'category' AND column_name = 'tax_rule_note');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `product` ADD COLUMN `audit_status` VARCHAR(20) NOT NULL DEFAULT ''APPROVED''', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'product' AND column_name = 'audit_status');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `product` ADD COLUMN `audit_remark` VARCHAR(500) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'product' AND column_name = 'audit_remark');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `product` ADD COLUMN `risk_level` VARCHAR(20) NOT NULL DEFAULT ''LOW''', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'product' AND column_name = 'risk_level');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `product` ADD COLUMN `restricted_flag` TINYINT NOT NULL DEFAULT 0', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'product' AND column_name = 'restricted_flag');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `subtotal_price` DECIMAL(10,2) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'subtotal_price');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `tax_estimated_amount` DECIMAL(10,2) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'tax_estimated_amount');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `shipping_fee_snapshot` DECIMAL(10,2) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'shipping_fee_snapshot');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `tax_rate_snapshot` DECIMAL(8,4) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'tax_rate_snapshot');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `exchange_rate_snapshot` DECIMAL(10,4) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'exchange_rate_snapshot');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `tax_included_flag` TINYINT NOT NULL DEFAULT 0', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'tax_included_flag');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `customs_clearance_status` VARCHAR(32) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'customs_clearance_status');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `crossborder_tracking_number` VARCHAR(100) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'crossborder_tracking_number');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `domestic_tracking_number` VARCHAR(100) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'domestic_tracking_number');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `tax_declaration_accepted` TINYINT NOT NULL DEFAULT 0', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'tax_declaration_accepted');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `restricted_declaration_accepted` TINYINT NOT NULL DEFAULT 0', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'restricted_declaration_accepted');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `audit_status` VARCHAR(20) NOT NULL DEFAULT ''PENDING''', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'audit_status');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `audit_remark` VARCHAR(500) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'audit_remark');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `audit_time` DATETIME NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'audit_time');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `refund_status` VARCHAR(32) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'refund_status');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `refund_amount` DECIMAL(10,2) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'refund_amount');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `refund_time` DATETIME NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'refund_time');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `payment_status` VARCHAR(32) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'payment_status');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `payment_channel` VARCHAR(32) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'payment_channel');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `payment_currency_snapshot` VARCHAR(10) NOT NULL DEFAULT ''CNY''', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'payment_currency_snapshot');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `international_shipping_fee_snapshot` DECIMAL(10,2) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'international_shipping_fee_snapshot');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `insurance_fee_snapshot` DECIMAL(10,2) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'insurance_fee_snapshot');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `tariff_amount_snapshot` DECIMAL(10,2) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'tariff_amount_snapshot');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `vat_amount_snapshot` DECIMAL(10,2) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'vat_amount_snapshot');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `consumption_tax_amount_snapshot` DECIMAL(10,2) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'consumption_tax_amount_snapshot');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `tax_mode_snapshot` VARCHAR(32) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'tax_mode_snapshot');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `origin_zone_snapshot` VARCHAR(32) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'origin_zone_snapshot');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `payment_submitted_time` DATETIME NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'payment_submitted_time');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `order` ADD COLUMN `payment_verified_time` DATETIME NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'payment_verified_time');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `after_sales_order` ADD COLUMN `seller_id` BIGINT NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'after_sales_order' AND column_name = 'seller_id');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `after_sales_order` ADD COLUMN `responsibility` VARCHAR(20) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'after_sales_order' AND column_name = 'responsibility');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `after_sales_order` ADD COLUMN `arbitration_result` VARCHAR(500) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'after_sales_order' AND column_name = 'arbitration_result');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `after_sales_order` ADD COLUMN `evidence_type` VARCHAR(20) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'after_sales_order' AND column_name = 'evidence_type');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `after_sales_order` ADD COLUMN `evidence_urls` TEXT NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'after_sales_order' AND column_name = 'evidence_urls');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `after_sales_order` ADD COLUMN `evidence_text` TEXT NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'after_sales_order' AND column_name = 'evidence_text');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `after_sales_order` ADD COLUMN `rule_decision` VARCHAR(20) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'after_sales_order' AND column_name = 'rule_decision');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `after_sales_order` ADD COLUMN `rule_reason` VARCHAR(500) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'after_sales_order' AND column_name = 'rule_reason');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `after_sales_order` ADD COLUMN `ai_score` DECIMAL(5,3) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'after_sales_order' AND column_name = 'ai_score');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `after_sales_order` ADD COLUMN `ai_suggestion` VARCHAR(20) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'after_sales_order' AND column_name = 'ai_suggestion');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `after_sales_order` ADD COLUMN `ai_reason` VARCHAR(500) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'after_sales_order' AND column_name = 'ai_reason');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `user` ADD COLUMN `kyc_status` VARCHAR(20) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'user' AND column_name = 'kyc_status');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `user` ADD COLUMN `kyc_files` TEXT NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'user' AND column_name = 'kyc_files');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `user` ADD COLUMN `kyc_remark` VARCHAR(500) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'user' AND column_name = 'kyc_remark');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `user` ADD COLUMN `terms_version` VARCHAR(20) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'user' AND column_name = 'terms_version');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `user` ADD COLUMN `terms_accepted_time` DATETIME NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'user' AND column_name = 'terms_accepted_time');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `user` ADD COLUMN `privacy_version` VARCHAR(20) NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'user' AND column_name = 'privacy_version');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE `user` ADD COLUMN `privacy_accepted_time` DATETIME NULL', 'SELECT 1') FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'user' AND column_name = 'privacy_accepted_time');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

UPDATE `community_post` SET `content_mode` = 'STANDARD' WHERE `content_mode` IS NULL OR `content_mode` = '';
UPDATE `community_post` SET `status` = 'PUBLISHED' WHERE `deleted` = 0 AND (`status` IS NULL OR `status` = '' OR `status` = 'PENDING_REVIEW');
-- Preserve existing legacy chat sessions before adding the pair uniqueness constraint.
SET @ddl = (SELECT IF((SELECT COUNT(*) FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'chat_session' AND column_name = 'buyer_id') > 0 AND (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE table_schema = DATABASE() AND table_name = 'chat_session' AND column_name = 'seller_id') > 0, 'UPDATE `chat_session` SET `user_a_id` = CASE WHEN `buyer_id` <= `seller_id` THEN `buyer_id` ELSE `seller_id` END, `user_b_id` = CASE WHEN `buyer_id` <= `seller_id` THEN `seller_id` ELSE `buyer_id` END, `unread_for_a` = CASE WHEN `buyer_id` <= `seller_id` THEN COALESCE(`unread_for_buyer`, 0) ELSE COALESCE(`unread_for_seller`, 0) END, `unread_for_b` = CASE WHEN `buyer_id` <= `seller_id` THEN COALESCE(`unread_for_seller`, 0) ELSE COALESCE(`unread_for_buyer`, 0) END WHERE `user_a_id` IS NULL OR `user_b_id` IS NULL', 'SELECT 1'));
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;
SET @ddl = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX `idx_user_a_id` ON `chat_session` (`user_a_id`)', 'SELECT 1') FROM information_schema.STATISTICS WHERE table_schema = DATABASE() AND table_name = 'chat_session' AND index_name = 'idx_user_a_id');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX `idx_user_b_id` ON `chat_session` (`user_b_id`)', 'SELECT 1') FROM information_schema.STATISTICS WHERE table_schema = DATABASE() AND table_name = 'chat_session' AND index_name = 'idx_user_b_id');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'CREATE UNIQUE INDEX `uk_user_pair` ON `chat_session` (`user_a_id`, `user_b_id`)', 'SELECT 1') FROM information_schema.STATISTICS WHERE table_schema = DATABASE() AND table_name = 'chat_session' AND index_name = 'uk_user_pair');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX `idx_status` ON `community_post` (`status`)', 'SELECT 1') FROM information_schema.STATISTICS WHERE table_schema = DATABASE() AND table_name = 'community_post' AND index_name = 'idx_status');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'CREATE UNIQUE INDEX `uk_currency` ON `exchange_rate` (`currency`)', 'SELECT 1') FROM information_schema.STATISTICS WHERE table_schema = DATABASE() AND table_name = 'exchange_rate' AND index_name = 'uk_currency');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX `idx_quote_date` ON `exchange_rate` (`quote_date`)', 'SELECT 1') FROM information_schema.STATISTICS WHERE table_schema = DATABASE() AND table_name = 'exchange_rate' AND index_name = 'idx_quote_date');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0, 'CREATE INDEX `idx_fetch_time` ON `exchange_rate` (`fetch_time`)', 'SELECT 1') FROM information_schema.STATISTICS WHERE table_schema = DATABASE() AND table_name = 'exchange_rate' AND index_name = 'idx_fetch_time');
PREPARE flyway_legacy_ddl FROM @ddl;
EXECUTE flyway_legacy_ddl;
DEALLOCATE PREPARE flyway_legacy_ddl;
