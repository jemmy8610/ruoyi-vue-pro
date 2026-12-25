package cn.iocoder.yudao.module.infra.dal.dataobject.job;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.quartz.core.handler.JobHandler;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.infra.enums.job.JobLogStatusEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 排程任務的執行日誌
 *
 * @author 芋道原始碼
 */
@TableName("infra_job_log")
@KeySequence("infra_job_log_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TenantIgnore
public class JobLogDO extends BaseDO {

    /**
     * 日誌編號
     */
    private Long id;
    /**
     * 任務編號
     *
     * 關聯 {@link JobDO#getId()}
     */
    private Long jobId;
    /**
     * 處理器的名字
     *
     * 冗餘欄位 {@link JobDO#getHandlerName()}
     */
    private String handlerName;
    /**
     * 處理器的引數
     *
     * 冗餘欄位 {@link JobDO#getHandlerParam()}
     */
    private String handlerParam;
    /**
     * 第幾次執行
     *
     * 用於區分是不是重試執行。如果是重試執行，則 index 大於 1
     */
    private Integer executeIndex;

    /**
     * 開始執行時間
     */
    private LocalDateTime beginTime;
    /**
     * 結束執行時間
     */
    private LocalDateTime endTime;
    /**
     * 執行時長，單位：毫秒
     */
    private Integer duration;
    /**
     * 狀態
     *
     * 列舉 {@link JobLogStatusEnum}
     */
    private Integer status;
    /**
     * 結果資料
     *
     * 成功時，使用 {@link JobHandler#execute(String)} 的結果
     * 失敗時，使用 {@link JobHandler#execute(String)} 的異常堆疊
     */
    private String result;

}
