-- 历史私有资产批次回滚（仅人工审查后执行）
-- 必须先设置：SET @cleanup_batch_id = 'approved-YYYYMMDD-NN';
-- 仅在目标字段仍为空/已删除时恢复，避免覆盖清理后的人工修改。
-- 脚本不会自动提交；末尾必须人工选择 manual COMMIT 或 ROLLBACK。

DELIMITER //
DROP PROCEDURE IF EXISTS assert_legacy_private_asset_rollback_batch//
CREATE PROCEDURE assert_legacy_private_asset_rollback_batch()
BEGIN
  IF @cleanup_batch_id IS NULL OR CHAR_LENGTH(TRIM(@cleanup_batch_id)) = 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'cleanup_batch_id is required';
  END IF;
END//
DELIMITER ;

CALL assert_legacy_private_asset_rollback_batch();
DROP PROCEDURE assert_legacy_private_asset_rollback_batch;

-- 回滚前检查：确认批次和 relative_path 文件清单。
SELECT `asset_id`, `asset_type`, `relative_path`, `original_deleted`
FROM `legacy_private_asset_cleanup_backup`
WHERE `cleanup_batch_id` = @cleanup_batch_id
ORDER BY `asset_id`;

START TRANSACTION;

UPDATE `user` u
JOIN `legacy_private_asset_cleanup_user_backup` b
  ON b.`cleanup_batch_id` = @cleanup_batch_id AND b.`user_id` = u.`id`
SET u.`kyc_files` = CASE
  WHEN u.`kyc_files` IS NULL THEN b.`kyc_files`
  ELSE JSON_SET(u.`kyc_files`, '$.paymentQrAssetId', JSON_EXTRACT(b.`kyc_files`, '$.paymentQrAssetId'))
END
WHERE (u.`kyc_files` IS NULL OR (JSON_VALID(u.`kyc_files`) AND JSON_EXTRACT(u.`kyc_files`, '$.paymentQrAssetId') IS NULL))
  AND JSON_VALID(b.`kyc_files`);

UPDATE `order` o
JOIN `legacy_private_asset_cleanup_order_backup` b
  ON b.`cleanup_batch_id` = @cleanup_batch_id AND b.`order_id` = o.`id`
SET o.`payment_proof` = b.`payment_proof`
WHERE o.`payment_proof` IS NULL;

UPDATE `payment_txn` p
JOIN `legacy_private_asset_cleanup_txn_backup` b
  ON b.`cleanup_batch_id` = @cleanup_batch_id AND b.`payment_txn_id` = p.`id`
SET p.`qr_code_url` = CASE WHEN p.`qr_code_url` IS NULL THEN b.`qr_code_url` ELSE p.`qr_code_url` END,
    p.`notify_raw` = CASE WHEN p.`notify_raw` IS NULL THEN b.`notify_raw` ELSE p.`notify_raw` END
WHERE p.`qr_code_url` IS NULL OR p.`notify_raw` IS NULL;

UPDATE `upload_asset` a
JOIN `legacy_private_asset_cleanup_backup` b
  ON b.`cleanup_batch_id` = @cleanup_batch_id AND b.`asset_id` = a.`id`
SET a.`deleted` = b.`original_deleted`
WHERE a.`deleted` = 1
  AND b.`original_deleted` = 0
  AND a.`relative_path` = b.`relative_path`;

SELECT a.`id` AS `asset_id`, a.`asset_type`, a.`relative_path`, a.`deleted`
FROM `upload_asset` a
JOIN `legacy_private_asset_cleanup_backup` b
  ON b.`cleanup_batch_id` = @cleanup_batch_id AND b.`asset_id` = a.`id`
ORDER BY a.`id`;

-- manual COMMIT：确认恢复范围后，只执行下面二选一命令。
-- COMMIT;
-- ROLLBACK;
