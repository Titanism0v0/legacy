-- 历史固定收款码与付款凭证治理脚本（仅人工审查后执行）
-- 1. 必须由操作者先设置非空批次号：SET @cleanup_batch_id = 'approved-YYYYMMDD-NN';
-- 2. 请在独立会话中执行；脚本不会自动提交，末尾必须人工选择 manual COMMIT 或 ROLLBACK。
-- 3. 先导出最后一个候选查询为 UTF-8 CSV/TSV 文件，供七天文件隔离脚本使用。
-- 4. 本脚本不删除文件、不 DELETE 数据，只处理精确匹配的 KYC_PAYMENT_QR/PAYMENT_PROOF 资产。

DELIMITER //
DROP PROCEDURE IF EXISTS assert_legacy_private_asset_cleanup_batch//
CREATE PROCEDURE assert_legacy_private_asset_cleanup_batch()
BEGIN
  IF @cleanup_batch_id IS NULL OR CHAR_LENGTH(TRIM(@cleanup_batch_id)) = 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'cleanup_batch_id is required';
  END IF;
END//
DELIMITER ;

CALL assert_legacy_private_asset_cleanup_batch();
DROP PROCEDURE assert_legacy_private_asset_cleanup_batch;

CREATE TABLE IF NOT EXISTS `legacy_private_asset_cleanup_backup` (
  `cleanup_batch_id` VARCHAR(64) NOT NULL,
  `asset_id` BIGINT NOT NULL,
  `owner_user_id` BIGINT NOT NULL,
  `asset_type` VARCHAR(32) NOT NULL,
  `relative_path` VARCHAR(255) NOT NULL,
  `bound_type` VARCHAR(32) NULL,
  `bound_id` BIGINT NULL,
  `original_deleted` TINYINT NOT NULL,
  `backup_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`cleanup_batch_id`, `asset_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `legacy_private_asset_cleanup_user_backup` (
  `cleanup_batch_id` VARCHAR(64) NOT NULL,
  `asset_id` BIGINT NOT NULL,
  `user_id` BIGINT NOT NULL,
  `kyc_files` TEXT NULL,
  PRIMARY KEY (`cleanup_batch_id`, `asset_id`, `user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `legacy_private_asset_cleanup_order_backup` (
  `cleanup_batch_id` VARCHAR(64) NOT NULL,
  `asset_id` BIGINT NOT NULL,
  `order_id` BIGINT NOT NULL,
  `payment_proof` VARCHAR(500) NULL,
  PRIMARY KEY (`cleanup_batch_id`, `asset_id`, `order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS `legacy_private_asset_cleanup_txn_backup` (
  `cleanup_batch_id` VARCHAR(64) NOT NULL,
  `asset_id` BIGINT NOT NULL,
  `payment_txn_id` BIGINT NOT NULL,
  `qr_code_url` VARCHAR(2048) NULL,
  `notify_raw` TEXT NULL,
  PRIMARY KEY (`cleanup_batch_id`, `asset_id`, `payment_txn_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

DROP TEMPORARY TABLE IF EXISTS `legacy_private_asset_cleanup_candidates`;
CREATE TEMPORARY TABLE `legacy_private_asset_cleanup_candidates` AS
SELECT a.`id` AS `asset_id`, a.`owner_user_id`, a.`asset_type`, a.`relative_path`,
       a.`bound_type`, a.`bound_id`, a.`deleted`
FROM `upload_asset` a
WHERE a.`deleted` = 0
  AND a.`asset_type` IN ('KYC_PAYMENT_QR', 'PAYMENT_PROOF');

-- 执行前检查：类型数量、引用数量和完整候选清单。
SELECT `asset_type`, COUNT(*) AS `candidate_count`
FROM `legacy_private_asset_cleanup_candidates`
GROUP BY `asset_type`;

SELECT COUNT(*) AS `matching_kyc_references`
FROM `user` u
JOIN `legacy_private_asset_cleanup_candidates` c
  ON c.`asset_type` = 'KYC_PAYMENT_QR'
 AND JSON_VALID(u.`kyc_files`)
 AND JSON_UNQUOTE(JSON_EXTRACT(u.`kyc_files`, '$.paymentQrAssetId')) = CAST(c.`asset_id` AS CHAR);

SELECT COUNT(*) AS `matching_order_references`
FROM `order` o
JOIN `legacy_private_asset_cleanup_candidates` c
  ON c.`asset_type` = 'PAYMENT_PROOF'
 AND (o.`payment_proof` = CAST(c.`asset_id` AS CHAR) OR o.`payment_proof` = c.`relative_path`);

SELECT `asset_id`, `asset_type`, `relative_path`
FROM `legacy_private_asset_cleanup_candidates`
ORDER BY `asset_id`;

START TRANSACTION;

INSERT INTO `legacy_private_asset_cleanup_backup`
  (`cleanup_batch_id`, `asset_id`, `owner_user_id`, `asset_type`, `relative_path`, `bound_type`, `bound_id`, `original_deleted`)
SELECT @cleanup_batch_id, c.`asset_id`, c.`owner_user_id`, c.`asset_type`, c.`relative_path`,
       c.`bound_type`, c.`bound_id`, c.`deleted`
FROM `legacy_private_asset_cleanup_candidates` c;

INSERT INTO `legacy_private_asset_cleanup_user_backup`
  (`cleanup_batch_id`, `asset_id`, `user_id`, `kyc_files`)
SELECT @cleanup_batch_id, c.`asset_id`, u.`id`, u.`kyc_files`
FROM `user` u
JOIN `legacy_private_asset_cleanup_candidates` c
  ON c.`asset_type` = 'KYC_PAYMENT_QR'
 AND JSON_VALID(u.`kyc_files`)
 AND JSON_UNQUOTE(JSON_EXTRACT(u.`kyc_files`, '$.paymentQrAssetId')) = CAST(c.`asset_id` AS CHAR);

INSERT INTO `legacy_private_asset_cleanup_order_backup`
  (`cleanup_batch_id`, `asset_id`, `order_id`, `payment_proof`)
SELECT @cleanup_batch_id, c.`asset_id`, o.`id`, o.`payment_proof`
FROM `order` o
JOIN `legacy_private_asset_cleanup_candidates` c
  ON c.`asset_type` = 'PAYMENT_PROOF'
 AND (o.`payment_proof` = CAST(c.`asset_id` AS CHAR) OR o.`payment_proof` = c.`relative_path`);

INSERT INTO `legacy_private_asset_cleanup_txn_backup`
  (`cleanup_batch_id`, `asset_id`, `payment_txn_id`, `qr_code_url`, `notify_raw`)
SELECT @cleanup_batch_id, c.`asset_id`, p.`id`, p.`qr_code_url`, p.`notify_raw`
FROM `payment_txn` p
JOIN `legacy_private_asset_cleanup_candidates` c
  ON c.`asset_type` = 'KYC_PAYMENT_QR'
 AND p.`channel` = 'LEGACY_QR'
 AND (p.`qr_code_url` = CAST(c.`asset_id` AS CHAR)
      OR p.`qr_code_url` = c.`relative_path`
      OR p.`qr_code_url` = CONCAT('/api/private-file/', c.`asset_id`));

UPDATE `user` u
JOIN `legacy_private_asset_cleanup_user_backup` b
  ON b.`cleanup_batch_id` = @cleanup_batch_id AND b.`user_id` = u.`id`
SET u.`kyc_files` = JSON_REMOVE(u.`kyc_files`, '$.paymentQrAssetId')
WHERE JSON_VALID(u.`kyc_files`)
  AND JSON_UNQUOTE(JSON_EXTRACT(u.`kyc_files`, '$.paymentQrAssetId')) = CAST(b.`asset_id` AS CHAR);

UPDATE `order` o
JOIN `legacy_private_asset_cleanup_order_backup` b
  ON b.`cleanup_batch_id` = @cleanup_batch_id AND b.`order_id` = o.`id`
SET o.`payment_proof` = NULL
WHERE o.`payment_proof` = b.`payment_proof`;

UPDATE `payment_txn` p
JOIN `legacy_private_asset_cleanup_txn_backup` b
  ON b.`cleanup_batch_id` = @cleanup_batch_id AND b.`payment_txn_id` = p.`id`
SET p.`qr_code_url` = NULL, p.`notify_raw` = NULL
WHERE p.`channel` = 'LEGACY_QR'
  AND p.`qr_code_url` = b.`qr_code_url`;

UPDATE `upload_asset` a
JOIN `legacy_private_asset_cleanup_backup` b
  ON b.`cleanup_batch_id` = @cleanup_batch_id AND b.`asset_id` = a.`id`
SET a.`deleted` = 1
WHERE a.`deleted` = 0
  AND a.`asset_type` IN ('KYC_PAYMENT_QR', 'PAYMENT_PROOF');

-- 受影响记录确认：均应与执行前候选/引用数一致。
SELECT COUNT(*) AS `backed_up_assets`
FROM `legacy_private_asset_cleanup_backup`
WHERE `cleanup_batch_id` = @cleanup_batch_id;

SELECT a.`id` AS `asset_id`, a.`asset_type`, a.`relative_path`, a.`deleted`
FROM `upload_asset` a
JOIN `legacy_private_asset_cleanup_backup` b
  ON b.`cleanup_batch_id` = @cleanup_batch_id AND b.`asset_id` = a.`id`
ORDER BY a.`id`;

-- manual COMMIT：确认上方计数与候选清单一致后，只执行下面二选一命令。
-- COMMIT;
-- ROLLBACK;
