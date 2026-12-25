package cn.iocoder.yudao.module.system.mq.message.sms;

import cn.iocoder.yudao.framework.common.core.KeyValue;
import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * 簡訊傳送訊息
 *
 * @author 芋道原始碼
 */
@Data
public class SmsSendMessage {

    /**
     * 簡訊日誌編號
     */
    @NotNull(message = "簡訊日誌編號不能為空")
    private Long logId;
    /**
     * 手機號碼
     */
    @NotNull(message = "手機號碼不能為空")
    private String mobile;
    /**
     * 簡訊渠道編號
     */
    @NotNull(message = "簡訊渠道編號不能為空")
    private Long channelId;
    /**
     * 簡訊 API 的範本編號
     */
    @NotNull(message = "簡訊 API 的範本編號不能為空")
    private String apiTemplateId;
    /**
     * 簡訊範本引數
     */
    private List<KeyValue<String, Object>> templateParams;

}
