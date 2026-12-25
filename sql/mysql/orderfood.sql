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
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '訂單狀態（0 未支付 10 備餐中 20 待取餐 30 已完成 40 退款中 50 已退款）',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '訂單備註',
  `creator` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '建立者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立時間',
  `updater` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新時間',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否刪除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租戶編號',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_orderfood_pickup_order_no`(`order_no` ASC) USING BTREE,
  INDEX `idx_orderfood_pickup_order_tenant_status`(`tenant_id` ASC, `status` ASC) USING BTREE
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
(30025, '自取訂單刪除', 'orderfood:pickup-order:delete', 3, 4, 30021, '', '', '', '', 0, b'1', b'1', b'1', '1', '1', b'0');

-- Grant menus to role_id = 1 (超級管理員) and role_id = 2 (普通角色) for tenant_id = 1
INSERT INTO `system_role_menu` (`role_id`, `menu_id`, `creator`, `updater`, `deleted`, `tenant_id`)
SELECT r.role_id, m.id, '1', '1', b'0', 1
FROM (SELECT 1 AS role_id UNION ALL SELECT 2 AS role_id) r
CROSS JOIN `system_menu` m
WHERE m.id IN (30001, 30002, 30003, 30004, 30005, 30006, 30007, 30008, 30009, 30010, 30011, 30012, 30013, 30014, 30015, 30016, 30020, 30021, 30022, 30023, 30024, 30025)
  AND NOT EXISTS (
    SELECT 1 FROM `system_role_menu` rm
    WHERE rm.role_id = r.role_id AND rm.menu_id = m.id AND rm.tenant_id = 1 AND rm.deleted = b'0'
  );

-- Append menu IDs to tenant package 111
UPDATE `system_tenant_package`
SET `menu_ids` = CONCAT(LEFT(`menu_ids`, CHAR_LENGTH(`menu_ids`) - 1), ', 30001, 30002, 30003, 30004, 30005, 30006, 30007, 30008, 30009, 30010, 30011, 30012, 30013, 30014, 30015, 30016, 30020, 30021, 30022, 30023, 30024, 30025]')
WHERE `id` = 111 AND `menu_ids` LIKE '[%]' AND `menu_ids` NOT LIKE '%30001%';

-- ----------------------------
-- Seed Data: Categories (tenant_id = 1)
-- ----------------------------
INSERT IGNORE INTO `orderfood_category` (`id`, `name`, `store_name`, `pic_url`, `sort`, `status`, `description`, `creator`, `updater`, `deleted`, `tenant_id`) VALUES
(1, '人氣招牌', '總店', '', 1, 0, '每日熱銷必點招牌餐點與主食', '1', '1', b'0', 1),
(2, '精選咖啡', '總店', '', 2, 0, '嚴選中深焙單品與義式咖啡', '1', '1', b'0', 1),
(3, '手搖茶飲', '總店', '', 3, 0, '臺灣高山茶葉現萃手搖飲品', '1', '1', b'0', 1),
(4, '輕食甜點', '信義店', '', 4, 0, '每日手工現烤輕食與精緻甜點', '1', '1', b'0', 1);

-- ----------------------------
-- Seed Data: Spec Rules (tenant_id = 1)
-- ----------------------------
INSERT IGNORE INTO `orderfood_spec_rule` (`id`, `rule_name`, `rule_value`, `creator`, `updater`, `deleted`, `tenant_id`) VALUES
(1, '手搖飲品規格', '[{"value":"杯型","detail":["中杯","大杯"]},{"value":"甜度","detail":["正常糖","微糖","無糖"]},{"value":"冰塊","detail":["正常冰","少冰","去冰"]}]', '1', '1', b'0', 1),
(2, '咖啡餐點規格', '[{"value":"杯型","detail":["標準杯","大杯"]},{"value":"溫度","detail":["冰","熱"]}]', '1', '1', b'0', 1);

-- ----------------------------
-- Seed Data: Products (tenant_id = 1)
-- ----------------------------
INSERT IGNORE INTO `orderfood_product` (`id`, `store_name`, `name`, `category_id`, `pic_url`, `slider_pic_urls`, `introduction`, `description`, `price`, `cost_price`, `market_price`, `spec_type`, `spec_items`, `give_integral`, `sort`, `status`, `creator`, `updater`, `deleted`, `tenant_id`) VALUES
(1, '總店', '黑糖珍珠鮮奶', 3, '', '[]', '手炒沖繩黑糖搭配 Q 彈珍珠與臺灣小農鮮乳', '<p>每日現煮黑糖珍珠，搭配香濃小農鮮奶，口感層次豐富。</p>', 65.00, 24.00, 75.00, 1, '[{"value":"杯型","detail":["中杯","大杯"]},{"value":"甜度","detail":["微糖","無糖"]}]', 6, 1, 1, '1', '1', b'0', 1),
(2, '總店', '美式精品咖啡', 2, '', '[]', '衣索比亞日曬中淺焙豆，帶有柑橘與花香尾韻', '<p>精選單品咖啡豆現磨萃取，冰熱皆宜，清爽順口。</p>', 75.00, 22.00, 90.00, 1, '[{"value":"杯型","detail":["標準杯","大杯"]},{"value":"溫度","detail":["冰","熱"]}]', 8, 2, 1, '1', '1', b'0', 1),
(3, '總店', '招牌臺式雞排便當', 1, '', '[]', '現炸酥脆厚切無骨雞排搭配三樣季節時蔬與滷蛋', '<p>使用臺灣溫體雞胸肉醃製入味，金黃酥脆，附贈古早味紅茶一杯。</p>', 135.00, 62.00, 150.00, 0, '[]', 13, 3, 1, '1', '1', b'0', 1),
(4, '信義店', '宇治抹茶生乳捲', 4, '', '[]', '日本京都宇治抹茶粉搭配北海道十勝生乳鮮奶油', '<p>微苦回甘的抹茶海綿蛋糕包裹輕盈生乳內餡，適合下午茶享用。</p>', 95.00, 38.00, 110.00, 0, '[]', 10, 4, 0, '1', '1', b'0', 1);

-- ----------------------------
-- Seed Data: Pickup Orders (tenant_id = 1)
-- ----------------------------
INSERT IGNORE INTO `orderfood_pickup_order` (`id`, `order_no`, `pickup_code`, `store_name`, `user_id`, `user_nickname`, `user_mobile`, `total_price`, `coupon_price`, `point_price`, `vip_price`, `pay_price`, `refund_price`, `pay_type`, `pay_status`, `pay_time`, `pay_serial_no`, `pickup_time`, `status`, `remark`, `creator`, `create_time`, `updater`, `deleted`, `tenant_id`) VALUES
(1, 'OF202612220001', 'A001', '總店', 1001, '陳小明', '0912345678', 205.00, 10.00, 0.00, 0.00, 195.00, 0.00, 1, 1, '2026-12-22 11:30:00', 'WX2026122211300001', '2026-12-22 11:50:00', 10, '不要香菜，飲料去冰', '1', '2026-12-22 11:29:15', '1', b'0', 1),
(2, 'OF202612220002', 'A002', '總店', 1002, '林雅婷', '0928765432', 160.00, 0.00, 0.00, 0.00, 160.00, 0.00, 2, 1, '2026-12-22 11:42:00', 'ALI2026122211420002', '2026-12-22 12:00:00', 20, '請附紙袋', '1', '2026-12-22 11:41:20', '1', b'0', 1),
(3, 'OF202612220003', 'A003', '總店', 1003, '王志明', '0935112233', 230.00, 0.00, 10.00, 10.00, 210.00, 0.00, 3, 1, '2026-12-22 10:15:00', 'BAL2026122210150003', '2026-12-22 10:35:00', 30, '', '1', '2026-12-22 10:14:30', '1', b'0', 1),
(4, 'OF202612220004', 'A004', '總店', 1004, '張美玲', '0988654321', 135.00, 0.00, 0.00, 0.00, 135.00, 0.00, 4, 1, '2026-12-22 12:05:00', 'CASH2026122212050004', '2026-12-22 12:25:00', 40, '買家臨時有事申請退款', '1', '2026-12-22 12:04:10', '1', b'0', 1);

-- ----------------------------
-- Seed Data: Pickup Order Items (tenant_id = 1)
-- ----------------------------
INSERT IGNORE INTO `orderfood_pickup_order_item` (`id`, `order_id`, `product_id`, `product_name`, `sku_name`, `pic_url`, `price`, `quantity`, `serve_status`, `creator`, `updater`, `deleted`, `tenant_id`) VALUES
(1, 1, 1, '黑糖珍珠鮮奶', '中杯,微糖', '', 65.00, 2, 1, '1', '1', b'0', 1),
(2, 1, 2, '美式精品咖啡', '標準杯,冰', '', 75.00, 1, 0, '1', '1', b'0', 1),
(3, 2, 2, '美式精品咖啡', '大杯,熱', '', 85.00, 1, 1, '1', '1', b'0', 1),
(4, 2, 1, '黑糖珍珠鮮奶', '大杯,無糖', '', 75.00, 1, 1, '1', '1', b'0', 1),
(5, 3, 3, '招牌臺式雞排便當', '預設規格', '', 135.00, 1, 1, '1', '1', b'0', 1),
(6, 3, 4, '宇治抹茶生乳捲', '預設規格', '', 95.00, 1, 1, '1', '1', b'0', 1),
(7, 4, 3, '招牌臺式雞排便當', '預設規格', '', 135.00, 1, 0, '1', '1', b'0', 1);

-- ----------------------------
-- Seed Data: Pickup Order Logs (tenant_id = 1)
-- ----------------------------
INSERT IGNORE INTO `orderfood_pickup_order_log` (`id`, `order_id`, `content`, `operator`, `creator`, `create_time`, `updater`, `deleted`, `tenant_id`) VALUES
(1, 1, '顧客下單並完成微信支付，金額 $195.00', '系統', '1', '2026-12-22 11:30:00', '1', b'0', 1),
(2, 1, '餐點「黑糖珍珠鮮奶」已出餐', '管理員', '1', '2026-12-22 11:36:00', '1', b'0', 1),
(3, 2, '顧客下單並完成支付寶支付，金額 $160.00', '系統', '1', '2026-12-22 11:42:00', '1', b'0', 1),
(4, 2, '訂單已完成出單，等待顧客取餐', '管理員', '1', '2026-12-22 11:48:00', '1', b'0', 1),
(5, 3, '顧客下單並完成餘額支付，金額 $210.00', '系統', '1', '2026-12-22 10:15:00', '1', b'0', 1),
(6, 3, '訂單已完成出單，等待顧客取餐', '管理員', '1', '2026-12-22 10:25:00', '1', b'0', 1),
(7, 3, '顧客已核銷取餐，訂單完成', '管理員', '1', '2026-12-22 10:34:00', '1', b'0', 1),
(8, 4, '顧客下單並完成現金支付，金額 $135.00', '系統', '1', '2026-12-22 12:05:00', '1', b'0', 1),
(9, 4, '顧客提出退款申請，等待管理員審核', '張美玲', '1', '2026-12-22 12:08:00', '1', b'0', 1);

SET FOREIGN_KEY_CHECKS = 1;
