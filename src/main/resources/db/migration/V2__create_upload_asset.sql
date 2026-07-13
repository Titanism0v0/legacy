-- P0 private assets. This migration is deliberately idempotent because
-- existing installations are baselined at V1 and may already have this table.
CREATE TABLE IF NOT EXISTS `upload_asset` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `owner_user_id` BIGINT NOT NULL,
  `asset_type` VARCHAR(32) NOT NULL,
  `relative_path` VARCHAR(255) NOT NULL,
  `bound_type` VARCHAR(32) NULL,
  `bound_id` BIGINT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `deleted` TINYINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_relative_path` (`relative_path`),
  KEY `idx_owner_type` (`owner_user_id`, `asset_type`),
  KEY `idx_bound` (`bound_type`, `bound_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='私有上传资产';
