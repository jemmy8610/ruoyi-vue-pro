SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for orderfood_category
-- ----------------------------
CREATE TABLE IF NOT EXISTS `orderfood_category` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '編號',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '分類名稱',
  `store_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '總店' COMMENT '所屬門店',
  `pic_url` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '分類圖片',
  `sort` int NOT NULL DEFAULT 0 COMMENT '分類排序',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '開啟狀態（0 開啟 1 關閉）',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '分類描述',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '點餐商品分類表';

-- ----------------------------
-- Table structure for orderfood_spec_rule
-- ----------------------------
CREATE TABLE IF NOT EXISTS `orderfood_spec_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '編號',
  `rule_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '規格名稱',
  `rule_value` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '規格值 JSON',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '點餐商品規格範本表';

-- ----------------------------
-- Table structure for orderfood_product
-- ----------------------------
CREATE TABLE IF NOT EXISTS `orderfood_product` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '編號',
  `store_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '總店' COMMENT '所屬門店',
  `name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '商品名稱',
  `category_id` bigint NOT NULL COMMENT '商品分類編號',
  `pic_url` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '商品封面圖',
  `slider_pic_urls` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '商品輪播圖 JSON',
  `introduction` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '商品簡介',
  `description` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '商品詳情',
  `price` decimal(10, 2) NOT NULL DEFAULT 0.00 COMMENT '售價',
  `cost_price` decimal(10, 2) NOT NULL DEFAULT 0.00 COMMENT '成本價',
  `market_price` decimal(10, 2) NOT NULL DEFAULT 0.00 COMMENT '原價',
  `spec_type` tinyint NOT NULL DEFAULT 0 COMMENT '規格型別（0 單規格 1 多規格）',
  `spec_items` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '多規格組定義 JSON',
  `give_integral` int NOT NULL DEFAULT 0 COMMENT '獲得積分',
  `sort` int NOT NULL DEFAULT 0 COMMENT '排序',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '上架狀態（1 上架 0 下架）',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_orderfood_product_category_id`(`category_id` ASC) USING BTREE,
  INDEX `idx_orderfood_product_tenant_status`(`tenant_id` ASC, `status` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '點餐商品表';

-- ----------------------------
-- Table structure for orderfood_pickup_order
-- ----------------------------
CREATE TABLE IF NOT EXISTS `orderfood_pickup_order` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '編號',
  `order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '訂單號',
  `pickup_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '取餐號',
  `store_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '總店' COMMENT '門店名稱',
  `user_id` bigint NOT NULL DEFAULT 0 COMMENT '買家編號',
  `user_nickname` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '買家暱稱',
  `user_mobile` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '買家電話',
  `guest_token` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '訪客識別碼',
  `total_price` decimal(10, 2) NOT NULL DEFAULT 0.00 COMMENT '商品總價',
  `coupon_price` decimal(10, 2) NOT NULL DEFAULT 0.00 COMMENT '優惠券折抵金額',
  `point_price` decimal(10, 2) NOT NULL DEFAULT 0.00 COMMENT '積分折抵金額',
  `vip_price` decimal(10, 2) NOT NULL DEFAULT 0.00 COMMENT '會員折扣金額',
  `pay_price` decimal(10, 2) NOT NULL DEFAULT 0.00 COMMENT '實際支付金額',
  `refund_price` decimal(10, 2) NOT NULL DEFAULT 0.00 COMMENT '退款金額',
  `pay_type` tinyint NOT NULL DEFAULT 1 COMMENT '支付方式（1 微信支付 2 支付寶支付 3 餘額支付 4 現金支付）',
  `pay_status` tinyint NOT NULL DEFAULT 0 COMMENT '支付狀態（0 未付款 1 已支付）',
  `pay_time` datetime NULL DEFAULT NULL COMMENT '支付時間',
  `pay_serial_no` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '支付流水號',
  `pickup_time` datetime NULL DEFAULT NULL COMMENT '預約取餐時間',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '訂單狀態（0 未支付 10 備餐中 20 待取餐 30 已完成 40 退款中 50 已退款 60 已取消）',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '訂單備註',
  `desk_id` bigint NULL DEFAULT NULL COMMENT '桌號編號',
  `desk_number` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '桌號快照',
  `floor_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '樓層名稱快照',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_orderfood_pickup_order_tenant_no`(`tenant_id` ASC, `order_no` ASC) USING BTREE,
  INDEX `idx_orderfood_pickup_order_tenant_status`(`tenant_id` ASC, `status` ASC) USING BTREE,
  INDEX `idx_orderfood_pickup_order_tenant_guest`(`tenant_id` ASC, `guest_token` ASC) USING BTREE,
  INDEX `idx_orderfood_pickup_order_tenant_desk`(`tenant_id` ASC, `desk_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '點餐自取訂單表';

-- ----------------------------
-- Table structure for orderfood_pickup_order_item
-- ----------------------------
CREATE TABLE IF NOT EXISTS `orderfood_pickup_order_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '編號',
  `order_id` bigint NOT NULL COMMENT '自取訂單編號',
  `product_id` bigint NOT NULL COMMENT '商品編號',
  `product_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '商品名稱',
  `sku_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '規格名稱',
  `pic_url` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '商品圖片',
  `price` decimal(10, 2) NOT NULL DEFAULT 0.00 COMMENT '單價',
  `quantity` int NOT NULL DEFAULT 1 COMMENT '數量',
  `serve_status` tinyint NOT NULL DEFAULT 0 COMMENT '出餐狀態（0 待出餐 1 已出餐）',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_orderfood_pickup_order_item_order_id`(`order_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '點餐自取訂單餐點明細表';

-- ----------------------------
-- Table structure for orderfood_pickup_order_log
-- ----------------------------
CREATE TABLE IF NOT EXISTS `orderfood_pickup_order_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '編號',
  `order_id` bigint NOT NULL COMMENT '自取訂單編號',
  `content` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '操作紀錄內容',
  `operator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '操作人',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_orderfood_pickup_order_log_order_id`(`order_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '點餐自取訂單操作紀錄表';

-- ----------------------------
-- Table structure for orderfood_desk_category
-- ----------------------------
CREATE TABLE IF NOT EXISTS `orderfood_desk_category` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '分類編號',
  `store_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '總店' COMMENT '所屬門店',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '分類名稱',
  `people_count` int NOT NULL DEFAULT 1 COMMENT '人數',
  `sort` int NOT NULL DEFAULT 0 COMMENT '分類排序',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '開啟狀態（0 開啟 1 關閉）',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_orderfood_desk_category_tenant_store`(`tenant_id` ASC, `store_name` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '門店桌號分類表';

-- ----------------------------
-- Table structure for orderfood_desk_floor
-- ----------------------------
CREATE TABLE IF NOT EXISTS `orderfood_desk_floor` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '樓層編號',
  `store_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '總店' COMMENT '所屬門店',
  `name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '樓層名稱（如 1F、2F、B1、頂樓）',
  `sort_order` int NOT NULL DEFAULT 0 COMMENT '排序',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '狀態（1 啟用 0 停用）',
  `active_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci GENERATED ALWAYS AS (IF(`deleted` = b'0', `name`, NULL)) STORED COMMENT '未刪除樓層名稱（供唯一索引使用）',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_orderfood_desk_floor_name`(`tenant_id` ASC, `store_name` ASC, `active_name` ASC) USING BTREE,
  UNIQUE INDEX `uk_orderfood_desk_floor_store`(`tenant_id` ASC, `store_name` ASC, `id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '門店樓層表';

-- ----------------------------
-- Table structure for orderfood_desk
-- ----------------------------
CREATE TABLE IF NOT EXISTS `orderfood_desk` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '編號',
  `store_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '總店' COMMENT '所屬門店',
  `category_id` bigint NULL DEFAULT NULL COMMENT '桌號分類編號',
  `floor_id` bigint NULL DEFAULT NULL COMMENT '樓層編號（NULL 表示未分樓層或門店未啟用樓層）',
  `number` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '桌號（全店唯一）',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '桌號名稱',
  `pic_url` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '桌面圖片',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '備註',
  `order_count` int NOT NULL DEFAULT 0 COMMENT '下單數',
  `consume_amount` decimal(10, 2) NOT NULL DEFAULT 0.00 COMMENT '消費金額',
  `last_order_time` datetime NULL DEFAULT NULL COMMENT '上次下單時間',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '狀態（1 啟用 0 停用）',
  `active_number` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci GENERATED ALWAYS AS (IF(`deleted` = b'0', `number`, NULL)) STORED COMMENT '未刪除桌號（供全店唯一索引使用）',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_orderfood_desk_number`(`tenant_id` ASC, `store_name` ASC, `active_number` ASC) USING BTREE,
  INDEX `idx_orderfood_desk_category_id`(`category_id` ASC) USING BTREE,
  INDEX `idx_orderfood_desk_floor`(`tenant_id` ASC, `store_name` ASC, `floor_id` ASC) USING BTREE,
  CONSTRAINT `fk_orderfood_desk_floor` FOREIGN KEY (`tenant_id`, `store_name`, `floor_id`) REFERENCES `orderfood_desk_floor` (`tenant_id`, `store_name`, `id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '門店桌號表';

-- ----------------------------
-- System Menus: 商品管理 (30001..30016) & 訂單管理 (30020..30025)
-- ----------------------------
INSERT IGNORE INTO `system_menu` (`id`, `name`, `permission`, `type`, `sort`, `parent_id`, `path`, `icon`, `component`, `component_name`, `status`, `visible`, `keep_alive`, `always_show`, `creator`, `updater`, `deleted`) VALUES
(30001, '商品管理', '', 1, 5, 0, '/orderfood-product', 'ep:goods', NULL, NULL, 0, b'1', b'1', b'1', '1', '1', b'0'),
(30002, '商品分類', '', 2, 1, 30001, 'category', 'ep:menu', 'orderfood/category/index', 'OrderFoodCategory', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30003, '商品分類查詢', 'orderfood:category:query', 3, 1, 30002, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30004, '商品分類新增', 'orderfood:category:create', 3, 2, 30002, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30005, '商品分類修改', 'orderfood:category:update', 3, 3, 30002, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30006, '商品分類刪除', 'orderfood:category:delete', 3, 4, 30002, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30007, '商品規格', '', 2, 2, 30001, 'spec-rule', 'ep:operation', 'orderfood/specRule/index', 'OrderFoodSpecRule', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30008, '商品規格查詢', 'orderfood:spec-rule:query', 3, 1, 30007, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30009, '商品規格新增', 'orderfood:spec-rule:create', 3, 2, 30007, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30010, '商品規格修改', 'orderfood:spec-rule:update', 3, 3, 30007, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30011, '商品規格刪除', 'orderfood:spec-rule:delete', 3, 4, 30007, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30012, '商品管理', '', 2, 3, 30001, 'product', 'ep:shopping-bag', 'orderfood/product/index', 'OrderFoodProduct', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30013, '商品查詢', 'orderfood:product:query', 3, 1, 30012, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30014, '商品新增', 'orderfood:product:create', 3, 2, 30012, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30015, '商品修改', 'orderfood:product:update', 3, 3, 30012, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30016, '商品刪除', 'orderfood:product:delete', 3, 4, 30012, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30020, '訂單管理', '', 1, 6, 0, '/orderfood-order', 'ep:tickets', NULL, NULL, 0, b'1', b'1', b'1', '1', '1', b'0'),
(30021, '自取訂單', '', 2, 1, 30020, 'pickup', 'ep:takeaway-box', 'orderfood/pickupOrder/index', 'OrderFoodPickupOrder', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30022, '自取訂單查詢', 'orderfood:pickup-order:query', 3, 1, 30021, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30023, '自取訂單修改', 'orderfood:pickup-order:update', 3, 2, 30021, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30024, '自取訂單退款', 'orderfood:pickup-order:refund', 3, 3, 30021, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30025, '自取訂單刪除', 'orderfood:pickup-order:delete', 3, 4, 30021, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30030, '門店管理', '', 1, 7, 0, '/orderfood-shop', 'ep:shop', NULL, NULL, 0, b'1', b'1', b'1', '1', '1', b'0'),
(30031, '桌號分類', '', 2, 1, 30030, 'desk-category', 'ep:grid', 'orderfood/deskCategory/index', 'OrderFoodDeskCategory', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30032, '桌號分類查詢', 'orderfood:desk-category:query', 3, 1, 30031, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30033, '桌號分類新增', 'orderfood:desk-category:create', 3, 2, 30031, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30034, '桌號分類修改', 'orderfood:desk-category:update', 3, 3, 30031, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30035, '桌號分類刪除', 'orderfood:desk-category:delete', 3, 4, 30031, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30036, '桌號分類匯出', 'orderfood:desk-category:export', 3, 5, 30031, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30040, '桌號管理', '', 2, 2, 30030, 'desk', 'ep:place', 'orderfood/desk/index', 'OrderFoodDesk', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30041, '桌號查詢', 'orderfood:desk:query', 3, 1, 30040, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30042, '桌號新增', 'orderfood:desk:create', 3, 2, 30040, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30043, '桌號修改', 'orderfood:desk:update', 3, 3, 30040, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30044, '桌號刪除', 'orderfood:desk:delete', 3, 4, 30040, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30045, '桌號匯出', 'orderfood:desk:export', 3, 5, 30040, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30046, '桌號匯入', 'orderfood:desk:import', 3, 6, 30040, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0'),
(30047, '樓層管理', 'orderfood:desk-floor:manage', 3, 7, 30040, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0');

-- Grant menus to role_id = 1 (超級管理員) for tenant_id = 1
INSERT INTO `system_role_menu` (`role_id`, `menu_id`, `creator`, `updater`, `deleted`, `tenant_id`)
SELECT r.role_id, m.id, '1', '1', b'0', 1
FROM (SELECT 1 AS role_id) r
CROSS JOIN `system_menu` m
WHERE m.id IN (30001, 30002, 30003, 30004, 30005, 30006, 30007, 30008, 30009, 30010, 30011, 30012, 30013, 30014, 30015, 30016, 30020, 30021, 30022, 30023, 30024, 30025, 30030, 30031, 30032, 30033, 30034, 30035, 30036, 30040, 30041, 30042, 30043, 30044, 30045, 30046, 30047)
  AND NOT EXISTS (
    SELECT 1 FROM `system_role_menu` rm
    WHERE rm.role_id = r.role_id AND rm.menu_id = m.id AND rm.tenant_id = 1 AND rm.deleted = b'0'
  );

-- Append menu IDs to tenant package 111
UPDATE `system_tenant_package`
SET `menu_ids` = CONCAT(LEFT(`menu_ids`, CHAR_LENGTH(`menu_ids`) - 1), ', 30001, 30002, 30003, 30004, 30005, 30006, 30007, 30008, 30009, 30010, 30011, 30012, 30013, 30014, 30015, 30016, 30020, 30021, 30022, 30023, 30024, 30025]')
WHERE `id` = 111 AND `menu_ids` LIKE '[%]' AND `menu_ids` NOT LIKE '%30001%';

UPDATE `system_tenant_package`
SET `menu_ids` = CONCAT(LEFT(`menu_ids`, CHAR_LENGTH(`menu_ids`) - 1), ', 30030, 30031, 30032, 30033, 30034, 30035, 30036, 30040, 30041, 30042, 30043, 30044, 30045, 30046, 30047]')
WHERE `id` = 111 AND `menu_ids` LIKE '[%]' AND `menu_ids` NOT LIKE '%30030%';

SET FOREIGN_KEY_CHECKS = 1;
