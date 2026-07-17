-- Additive governance schema for retiring executable legacy QR payments.
-- This migration intentionally performs no data updates and no deletes.

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `order` ADD COLUMN `buyer_hidden` TINYINT NOT NULL DEFAULT 0',
    'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'buyer_hidden');
PREPARE flyway_v5_ddl FROM @ddl;
EXECUTE flyway_v5_ddl;
DEALLOCATE PREPARE flyway_v5_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `order` ADD COLUMN `seller_hidden` TINYINT NOT NULL DEFAULT 0',
    'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE table_schema = DATABASE() AND table_name = 'order' AND column_name = 'seller_hidden');
PREPARE flyway_v5_ddl FROM @ddl;
EXECUTE flyway_v5_ddl;
DEALLOCATE PREPARE flyway_v5_ddl;

SET @ddl = (SELECT IF(COUNT(*) = 0,
    'ALTER TABLE `payment_txn` ADD COLUMN `admin_remark` VARCHAR(500) NULL',
    'SELECT 1')
    FROM information_schema.COLUMNS
    WHERE table_schema = DATABASE() AND table_name = 'payment_txn' AND column_name = 'admin_remark');
PREPARE flyway_v5_ddl FROM @ddl;
EXECUTE flyway_v5_ddl;
DEALLOCATE PREPARE flyway_v5_ddl;

CREATE TABLE IF NOT EXISTS `payment_txn_admin_audit` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `payment_txn_id` BIGINT NOT NULL,
  `order_id` BIGINT NOT NULL,
  `admin_user_id` BIGINT NOT NULL,
  `action` VARCHAR(32) NOT NULL,
  `before_json` VARCHAR(2000) NOT NULL,
  `after_json` VARCHAR(2000) NOT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_payment_txn_id` (`payment_txn_id`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_admin_user_id` (`admin_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
