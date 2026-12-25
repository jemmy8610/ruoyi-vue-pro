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

    // ========== 自取訂單 1-030-004-000 ==========
    ErrorCode PICKUP_ORDER_NOT_EXISTS = new ErrorCode(1_030_004_000, "自取訂單不存在");
    ErrorCode PICKUP_ORDER_ITEM_NOT_EXISTS = new ErrorCode(1_030_004_001, "訂單餐點明細不存在");
    ErrorCode PICKUP_ORDER_STATUS_ERROR = new ErrorCode(1_030_004_002, "目前訂單狀態不允許此操作");

}
