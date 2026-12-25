package cn.iocoder.yudao.module.infra.dal.dataobject.job;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.infra.enums.job.JobStatusEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 排程任務 DO
 *
 * @author 芋道原始碼
 */
@TableName("infra_job")
@KeySequence("infra_job_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TenantIgnore
public class JobDO extends BaseDO {

    /**
     * 任務編號
     */
    @TableId
    private Long id;
    /**
     * 任務名稱
     */
    private String name;
    /**
     * 任務狀態
     *
     * 列舉 {@link JobStatusEnum}
     */
    private Integer status;
    /**
     * 處理器的名字
     */
    private String handlerName;
    /**
     * 處理器的引數
     */
    private String handlerParam;
    /**
     * CRON 表示式
     */
    private String cronExpression;

    // ========== 重試相關欄位 ==========
    /**
     * 重試次數
     * 如果不重試，則設定為 0
     */
    private Integer retryCount;
    /**
     * 重試間隔，單位：毫秒
     * 如果沒有間隔，則設定為 0
     */
    private Integer retryInterval;

    // ========== 監控相關欄位 ==========
    /**
     * 監控超時時間，單位：毫秒
     * 為空時，表示不監控
     *
     * 注意，這裡的超時的目的，不是進行任務的取消，而是告警任務的執行時間過長
     */
    private Integer monitorTimeout;

}
