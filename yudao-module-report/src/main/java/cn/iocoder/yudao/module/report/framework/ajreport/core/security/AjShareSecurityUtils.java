package cn.iocoder.yudao.module.report.framework.ajreport.core.security;

import java.util.function.Supplier;

/**
 * AJ 報表取數的安全工具類：按執行緒標記目前取數的訪問方式，由資料集取數讀取
 * 1. 匿名分享：不採用執行緒裡的宿主登入身份，見 {@link #executeAsShare(Supplier)}
 * 2. 只接受資料集宣告的引數：沒有設計許可權的登入使用者看表，見 {@link #executeWithDeclaredParams(Supplier)}
 *
 * @author 芋道原始碼
 */
public final class AjShareSecurityUtils {

    /**
     * 目前執行緒正在執行匿名分享的取數，見 {@link #executeAsShare(Supplier)}
     */
    private static final ThreadLocal<Boolean> SHARE_EXECUTION = new ThreadLocal<>();
    /**
     * 目前執行緒的取數只接受資料集宣告的引數：沒有報表設計許可權的登入看表取數時置位，見 {@link #executeWithDeclaredParams(Supplier)}。
     * 與匿名分享的區別：只限引數範圍，登入身份照常
     */
    private static final ThreadLocal<Boolean> DECLARED_PARAMS_ONLY = new ThreadLocal<>();

    /**
     * 按匿名分享訪問執行：匿名分享的 ForShare 服務方法（Excel 預覽、匯出，大屏取數）用它包住取數，執行完恢復。
     * 取數時據此不採用執行緒裡碰巧帶著的宿主登入身份（分享介面 PermitAll，帶著管理後台的權杖訪問時宿主仍會解析出登入使用者）；
     * 按執行緒標記，不依賴請求上下文，直接呼叫服務時同樣生效
     *
     * @param supplier 取數
     * @return 取數結果
     */
    public static <T> T executeAsShare(Supplier<T> supplier) {
        if (Boolean.TRUE.equals(SHARE_EXECUTION.get())) {
            return supplier.get();
        }
        SHARE_EXECUTION.set(Boolean.TRUE);
        try {
            return supplier.get();
        } finally {
            SHARE_EXECUTION.remove();
        }
    }

    /**
     * 目前是否在執行匿名分享的取數，見 {@link #executeAsShare(Supplier)}
     */
    public static boolean isShareExecution() {
        return Boolean.TRUE.equals(SHARE_EXECUTION.get());
    }

    /**
     * 按「只接受資料集宣告的引數」執行：登入看表（大屏、Excel、PDF、Word 的預覽與匯出）時，
     * 沒有報表設計許可權（見 AjReportService#validateReportViewable）的用它包住取數，執行完恢復。
     * 請求引數只保留資料集宣告的引數和分頁引數，其餘丟棄，見 AjDataSetServiceImpl#filterShareContext。
     * 原因：引數值雖只作為繫結值，但 SQL 裡沒宣告的 ${變數}、--#if 指令、前置處理指令碼仍會讀取請求引數，
     * 不過濾時看表的人可以傳入資料集作者沒開放的變數，改變取數結果。
     * 有報表設計許可權的走設計入口，同樣不限登記的資料集，按設計除錯放開引數範圍；這不代表有資料集的修改許可權。
     * 與匿名分享的區別：仍採用登入身份，登入使用者變數、結果快取照常；
     * 按執行緒標記，Excel 單元格展開等深層取數不用逐層傳參
     *
     * @param supplier 取數
     * @return 取數結果
     */
    public static <T> T executeWithDeclaredParams(Supplier<T> supplier) {
        if (Boolean.TRUE.equals(DECLARED_PARAMS_ONLY.get())) {
            return supplier.get();
        }
        DECLARED_PARAMS_ONLY.set(Boolean.TRUE);
        try {
            return supplier.get();
        } finally {
            DECLARED_PARAMS_ONLY.remove();
        }
    }

    /**
     * 目前取數是否只接受資料集宣告的引數和分頁引數：匿名分享同樣限制，或在 {@link #executeWithDeclaredParams(Supplier)} 裡
     */
    public static boolean isDeclaredParamsOnly() {
        return isShareExecution() || Boolean.TRUE.equals(DECLARED_PARAMS_ONLY.get());
    }

}
