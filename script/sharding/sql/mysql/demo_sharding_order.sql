-- ----------------------------
-- 分庫分表示例：2 個物理庫 × 每庫 2 張物理表，對應邏輯表 demo_sharding_order
--
-- 1. 分片規則見 src/main/resources/sharding/sharding.yaml：
--    分庫：ds_${user_id % 2}，分表：demo_sharding_order_${user_id.intdiv(2) % 2}
-- 2. 本指令碼使用「庫名.表名」，可以在同一個 MySQL 例項上直接執行；
--    如果 ds_0、ds_1 是兩個不同的 MySQL 例項，則分別執行對應庫的語句
-- 3. 主鍵 id 由應用的雪花演算法生成，所以不使用 AUTO_INCREMENT
-- 4. 不要在 master 主庫建立同名的 demo_sharding_order 表，避免資料來源切換失效時“靜默”寫入主庫
-- ----------------------------

CREATE DATABASE IF NOT EXISTS `yudao_sharding_0` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS `yudao_sharding_1` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- ----------------------------
-- ds_0：yudao_sharding_0
-- ----------------------------
CREATE TABLE IF NOT EXISTS `yudao_sharding_0`.`demo_sharding_order_0` (
  `id` bigint NOT NULL COMMENT '編號',
  `user_id` bigint NOT NULL COMMENT '使用者編號（分片鍵）',
  `name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '訂單名稱',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_user_id` (`user_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '分庫分表示例訂單表';

CREATE TABLE IF NOT EXISTS `yudao_sharding_0`.`demo_sharding_order_1` (
  `id` bigint NOT NULL COMMENT '編號',
  `user_id` bigint NOT NULL COMMENT '使用者編號（分片鍵）',
  `name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '訂單名稱',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_user_id` (`user_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '分庫分表示例訂單表';

-- ----------------------------
-- ds_1：yudao_sharding_1
-- ----------------------------
CREATE TABLE IF NOT EXISTS `yudao_sharding_1`.`demo_sharding_order_0` (
  `id` bigint NOT NULL COMMENT '編號',
  `user_id` bigint NOT NULL COMMENT '使用者編號（分片鍵）',
  `name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '訂單名稱',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_user_id` (`user_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '分庫分表示例訂單表';

CREATE TABLE IF NOT EXISTS `yudao_sharding_1`.`demo_sharding_order_1` (
  `id` bigint NOT NULL COMMENT '編號',
  `user_id` bigint NOT NULL COMMENT '使用者編號（分片鍵）',
  `name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '訂單名稱',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_user_id` (`user_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '分庫分表示例訂單表';
