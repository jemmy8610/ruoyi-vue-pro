package cn.iocoder.yudao.module.report.dal.redis;

/**
 * Report Redis Key 常量
 *
 * @author 芋道原始碼
 */
public interface RedisKeyConstants {

    /**
     * UReport2 報表範本的版本號
     *
     * 範本儲存、刪除時更新為新的隨機值，各例項據此判斷本地快取的範本定義是否過期；不設定過期時間，避免過期後誤判為未修改
     *
     * KEY 格式：report:ureport2_file_version:{tenantId}:{file}
     * VALUE 資料格式：String 隨機版本號
     */
    String UREPORT2_FILE_VERSION = "report:ureport2_file_version:%d:%s";

    /**
     * AJ-Report 分享碼（口令）輸錯次數
     *
     * 第一次輸錯時設定過期時間；達到上限後重新整理為鎖定時長，鎖定期間拒絕一切驗證
     *
     * KEY 格式：report:aj:share_verify_fail:{shareCode}
     * VALUE 資料格式：String 輸錯次數
     */
    String AJ_SHARE_VERIFY_FAIL = "report:aj:share_verify_fail:%s";

}
