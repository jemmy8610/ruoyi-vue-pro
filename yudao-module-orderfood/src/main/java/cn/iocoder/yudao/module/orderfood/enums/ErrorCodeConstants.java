package cn.iocoder.yudao.module.orderfood.enums;

import cn.iocoder.yudao.framework.common.exception.ErrorCode;

/**
 * OrderFood 錯誤碼列舉類
 * <p>
 * orderfood 系統，使用 1-030-000-000 段
 */
public interface ErrorCodeConstants {

    // ========== 商品分類 1-030-001-000 ==========
    ErrorCode CATEGORY_NOT_EXISTS = new ErrorCode(1_030_001_000, "商品分類不存在");
    ErrorCode CATEGORY_HAS_PRODUCTS = new ErrorCode(1_030_001_001, "該分類下仍有商品，無法刪除");

    // ========== 商品規格 1-030-002-000 ==========
    ErrorCode SPEC_RULE_NOT_EXISTS = new ErrorCode(1_030_002_000, "商品規格不存在");

    // ========== 商品管理 1-030-003-000 ==========
    ErrorCode PRODUCT_NOT_EXISTS = new ErrorCode(1_030_003_000, "商品不存在");
    ErrorCode PRODUCT_IDS_LIMIT_EXCEEDED = new ErrorCode(1_030_003_001, "單次查詢商品數量不可超過 100 筆");

    // ========== 自取訂單 1-030-004-000 ==========
    ErrorCode PICKUP_ORDER_NOT_EXISTS = new ErrorCode(1_030_004_000, "自取訂單不存在");
    ErrorCode PICKUP_ORDER_ITEM_NOT_EXISTS = new ErrorCode(1_030_004_001, "訂單餐點明細不存在");
    ErrorCode PICKUP_ORDER_STATUS_ERROR = new ErrorCode(1_030_004_002, "目前訂單狀態不允許此操作");
    ErrorCode PICKUP_ORDER_GUEST_TOKEN_INVALID = new ErrorCode(1_030_004_003, "訪客識別碼無效");
    ErrorCode PICKUP_ORDER_PRICE_CHANGED = new ErrorCode(1_030_004_004, "商品價格已變動，請重新確認");
    ErrorCode PICKUP_ORDER_SPEC_INVALID = new ErrorCode(1_030_004_005, "商品規格無效，請重新選擇");
    ErrorCode PICKUP_ORDER_STORE_MISMATCH = new ErrorCode(1_030_004_006, "單筆訂單僅能選擇同一門店的商品");
    ErrorCode PICKUP_ORDER_ACTIVE_LIMIT_EXCEEDED = new ErrorCode(1_030_004_007, "目前未完成訂單已達上限（最多 3 筆），請取餐後再下單");
    ErrorCode PICKUP_ORDER_CANCEL_NOT_ALLOWED = new ErrorCode(1_030_004_008, "訂單已付款或已有餐點出餐，無法取消");
    ErrorCode PICKUP_ORDER_NO_GENERATE_FAILED = new ErrorCode(1_030_004_009, "建立訂單失敗，請稍後重試");

    // ========== 桌號分類 1-030-005-000 ==========
    ErrorCode DESK_CATEGORY_NOT_EXISTS = new ErrorCode(1_030_005_000, "桌號分類不存在");
    ErrorCode DESK_CATEGORY_HAS_DESKS = new ErrorCode(1_030_005_001, "該桌號分類下仍有桌號，無法刪除");
    ErrorCode DESK_CATEGORY_STORE_MISMATCH = new ErrorCode(1_030_005_002, "桌號分類不屬於所選門店");

    // ========== 門店樓層 1-030-006-000 ==========
    ErrorCode DESK_FLOOR_NOT_EXISTS = new ErrorCode(1_030_006_000, "樓層不存在");
    ErrorCode DESK_FLOOR_NAME_DUPLICATE = new ErrorCode(1_030_006_001, "同門店已存在相同名稱的樓層");
    ErrorCode DESK_FLOOR_HAS_DESKS = new ErrorCode(1_030_006_002, "該樓層下仍有桌號，請先移轉桌號後再刪除");
    ErrorCode DESK_FLOOR_STORE_MISMATCH = new ErrorCode(1_030_006_003, "樓層不屬於所選門店");
    ErrorCode DESK_FLOOR_DISABLED = new ErrorCode(1_030_006_004, "所選樓層已停用，請選擇啟用中的樓層");

    // ========== 桌號管理 1-030-007-000 ==========
    ErrorCode DESK_NOT_EXISTS = new ErrorCode(1_030_007_000, "桌號不存在");
    ErrorCode DESK_NUMBER_DUPLICATE = new ErrorCode(1_030_007_001, "同門店已存在相同桌號（{}）");
    ErrorCode DESK_FLOOR_REQUIRED = new ErrorCode(1_030_007_002, "該門店已啟用樓層，請選擇所屬樓層");
    ErrorCode DESK_BATCH_RANGE_INVALID = new ErrorCode(1_030_007_003, "桌號範圍無效，起始編號不可大於結束編號");
    ErrorCode DESK_BATCH_LIMIT_EXCEEDED = new ErrorCode(1_030_007_004, "單次批次新增桌號不可超過 200 筆");
    ErrorCode DESK_IMPORT_LIST_EMPTY = new ErrorCode(1_030_007_005, "匯入桌號資料不可為空");
    ErrorCode DESK_ASSIGN_STORE_MISMATCH = new ErrorCode(1_030_007_006, "批次指定的桌號必須屬於同一門店");
    ErrorCode DESK_DISABLED = new ErrorCode(1_030_007_007, "該桌號已停用，無法點餐");

}
