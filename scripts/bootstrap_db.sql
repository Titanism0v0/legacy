-- Usage:
--   mysql -u root -p < scripts/bootstrap_db.sql
-- Deprecated. Application schema is now owned by Flyway migrations.
-- Use scripts/mysql_rebuild_and_verify.sh --mode rebuild with a disposable
-- database instead. This file intentionally performs no schema changes.

SET NAMES utf8mb4;
SET character_set_client = utf8mb4;
SET character_set_connection = utf8mb4;
SET character_set_results = utf8mb4;

SELECT 'Deprecated: use Flyway through the application or mysql_rebuild_and_verify.sh' AS message;

