-- ----------------------------
-- 分散式事務示例：2 個獨立的演示庫，各自包含一張業務表 + Seata AT 模式的 undo_log 表
--
-- 1. yudao_seata_order：訂單庫，對應 seata_order 資料來源（單體：yudao-server；微服務：system-server 發起方）
--    yudao_seata_account：帳戶庫，對應 seata_account 資料來源（單體：yudao-server；微服務：infra-server 參與方）
-- 2. 本指令碼使用「庫名.表名」，可以在同一個 MySQL 例項上直接執行，可重複執行；
--    如果兩個庫在不同的 MySQL 例項上，則分別執行對應庫的語句
-- 3. undo_log 必須和業務表在同一個庫中，Seata Server 不需要這張表
-- 4. 不會修改 master 主庫，也不會刪除已有的庫、表、資料
-- ----------------------------

CREATE DATABASE IF NOT EXISTS `yudao_seata_order` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS `yudao_seata_account` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- ----------------------------
-- 訂單庫：yudao_seata_order
-- ----------------------------
CREATE TABLE IF NOT EXISTS `yudao_seata_order`.`demo_seata_order` (
  `id` bigint NOT NULL COMMENT '訂單編號（由呼叫方傳入，作為冪等主鍵）',
  `user_id` bigint NOT NULL COMMENT '使用者編號',
  `amount` int NOT NULL COMMENT '訂單金額，單位：分',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_user_id` (`user_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '分散式事務示例訂單表';

-- ----------------------------
-- 帳戶庫：yudao_seata_account
-- ----------------------------
CREATE TABLE IF NOT EXISTS `yudao_seata_account`.`demo_seata_account` (
  `id` bigint NOT NULL COMMENT '帳戶編號',
  `user_id` bigint NOT NULL COMMENT '使用者編號',
  `balance` int NOT NULL DEFAULT 0 COMMENT '餘額，單位：分',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_tenant_user` (`tenant_id`, `user_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '分散式事務示例帳戶表';

-- 演示帳戶：租戶 1、使用者 1，初始餘額 100 分；已存在時不覆蓋（INSERT IGNORE），隻影響本演示庫
INSERT IGNORE INTO `yudao_seata_account`.`demo_seata_account` (`id`, `user_id`, `balance`, `tenant_id`) VALUES (1, 1, 100, 1);

-- ----------------------------
-- undo_log：AT 模式的回滾日誌，兩個演示庫各一張
--
-- 表結構來自 Apache Seata 2.6.0 的 script/client/at/db/mysql.sql：
-- https://github.com/apache/incubator-seata/blob/v2.6.0/script/client/at/db/mysql.sql
-- Licensed to the Apache Software Foundation (ASF) under the Apache License, Version 2.0
-- （http://www.apache.org/licenses/LICENSE-2.0）。
-- 與官方指令碼的差異：官方使用單獨的 ALTER TABLE 新增 ix_log_created 索引，這裡寫入 CREATE TABLE，便於重複執行；欄位、索引保持一致。
-- ----------------------------
CREATE TABLE IF NOT EXISTS `yudao_seata_order`.`undo_log`
(
    `branch_id`     BIGINT       NOT NULL COMMENT 'branch transaction id',
    `xid`           VARCHAR(128) NOT NULL COMMENT 'global transaction id',
    `context`       VARCHAR(128) NOT NULL COMMENT 'undo_log context,such as serialization',
    `rollback_info` LONGBLOB     NOT NULL COMMENT 'rollback info',
    `log_status`    INT(11)      NOT NULL COMMENT '0:normal status,1:defense status',
    `log_created`   DATETIME(6)  NOT NULL COMMENT 'create datetime',
    `log_modified`  DATETIME(6)  NOT NULL COMMENT 'modify datetime',
    UNIQUE KEY `ux_undo_log` (`xid`, `branch_id`),
    KEY `ix_log_created` (`log_created`)
) ENGINE = InnoDB AUTO_INCREMENT = 1 DEFAULT CHARSET = utf8mb4 COMMENT ='AT transaction mode undo table';

CREATE TABLE IF NOT EXISTS `yudao_seata_account`.`undo_log`
(
    `branch_id`     BIGINT       NOT NULL COMMENT 'branch transaction id',
    `xid`           VARCHAR(128) NOT NULL COMMENT 'global transaction id',
    `context`       VARCHAR(128) NOT NULL COMMENT 'undo_log context,such as serialization',
    `rollback_info` LONGBLOB     NOT NULL COMMENT 'rollback info',
    `log_status`    INT(11)      NOT NULL COMMENT '0:normal status,1:defense status',
    `log_created`   DATETIME(6)  NOT NULL COMMENT 'create datetime',
    `log_modified`  DATETIME(6)  NOT NULL COMMENT 'modify datetime',
    UNIQUE KEY `ux_undo_log` (`xid`, `branch_id`),
    KEY `ix_log_created` (`log_created`)
) ENGINE = InnoDB AUTO_INCREMENT = 1 DEFAULT CHARSET = utf8mb4 COMMENT ='AT transaction mode undo table';
