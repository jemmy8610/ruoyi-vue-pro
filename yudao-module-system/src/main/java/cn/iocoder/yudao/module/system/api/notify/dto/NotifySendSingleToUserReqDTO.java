package cn.iocoder.yudao.module.system.api.notify.dto;

import lombok.Data;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

/**
 * 站內信傳送給 Admin 或者 Member 使用者
 *
 * @author xrcoder
 */
@Data
public class NotifySendSingleToUserReqDTO {

    /**
     * 使用者編號
     */
    @NotNull(message = "使用者編號不能為空")
    private Long userId;

    /**
     * 站內信模板編號
     */
    @NotEmpty(message = "站內信模板編號不能為空")
    private String templateCode;

    /**
     * 站內信模板引數
     */
    private Map<String, Object> templateParams;
}
