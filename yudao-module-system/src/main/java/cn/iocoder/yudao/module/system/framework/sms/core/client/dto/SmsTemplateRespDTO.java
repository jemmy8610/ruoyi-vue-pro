package cn.iocoder.yudao.module.system.framework.sms.core.client.dto;

import cn.iocoder.yudao.module.system.framework.sms.core.enums.SmsTemplateAuditStatusEnum;
import lombok.Data;

/**
 * 簡訊模板 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class SmsTemplateRespDTO {

    /**
     * 模板編號
     */
    private String id;
    /**
     * 簡訊內容
     */
    private String content;
    /**
     * 稽核狀態
     *
     * 列舉 {@link SmsTemplateAuditStatusEnum}
     */
    private Integer auditStatus;
    /**
     * 稽核未透過的理由
     */
    private String auditReason;

}
