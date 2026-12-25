package cn.iocoder.yudao.module.system.api.sms.dto.send;

import cn.iocoder.yudao.framework.common.validation.Mobile;
import lombok.Data;

import jakarta.validation.constraints.NotEmpty;
import java.util.Map;

/**
 * 簡訊傳送給 Admin 或者 Member 使用者
 *
 * @author 芋道原始碼
 */
@Data
public class SmsSendSingleToUserReqDTO {

    /**
     * 使用者編號
     */
    private Long userId;
    /**
     * 手機號碼
     */
    @Mobile
    private String mobile;
    /**
     * 簡訊範本編號
     */
    @NotEmpty(message = "簡訊範本編號不能為空")
    private String templateCode;
    /**
     * 簡訊範本引數
     */
    private Map<String, Object> templateParams;

}
