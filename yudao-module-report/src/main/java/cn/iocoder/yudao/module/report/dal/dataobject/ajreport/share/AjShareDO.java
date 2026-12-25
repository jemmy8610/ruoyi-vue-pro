package cn.iocoder.yudao.module.report.dal.dataobject.ajreport.share;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

import java.time.LocalDateTime;

/**
 * AJ 報表分享 DO
 *
 * @author 芋道原始碼
 */
@TableName("report_aj_share")
@KeySequence("report_aj_share_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AjShareDO extends TenantBaseDO {

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 分享編碼，唯一，系統生成
     */
    private String code;
    /**
     * 有效天數，0 表示永久
     */
    private Integer validDays;
    /**
     * 過期時間，永久分享為 2099-01-01
     */
    private LocalDateTime expireTime;
    /**
     * 訪問權杖種子，隨機生成，用於簽發和驗證匿名訪問權杖
     */
    private String tokenSeed;
    /**
     * 分享連結：應用內路徑 /report/aj/share-link/{分享編碼}，不含域名和前端部署路徑
     */
    private String url;
    /**
     * 訪問密碼，為空表示不需要密碼
     */
    private String password;
    /**
     * 報表編碼
     *
     * 關聯 {@link AjReportDO#getCode()}
     */
    private String reportCode;
    /**
     * 報表型別，建立分享時取自報表目錄寫入，之後不變
     *
     * 列舉 {@link AjReportTypeEnum}；匿名訪問要求目前同編碼報表的型別與它相同，為空（升級前的舊分享）時不可存取
     */
    private String reportType;
    /**
     * 報表名稱快照
     *
     * 冗餘 {@link AjReportDO#getName()}，建立分享時寫入，報表改名後不同步；用於管理列表按名稱查詢
     */
    private String reportName;

}
