package cn.iocoder.yudao.module.system.api.social.dto;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/**
 * 微信小程式訂閱訊息傳送 Request DTO
 *
 * @author HUIHUI
 */
@Data
public class SocialWxaSubscribeMessageSendReqDTO {

    /**
     * 使用者編號
     *
     * 關聯 MemberUserDO 的 id 編號
     * 關聯 AdminUserDO 的 id 編號
     */
    @NotNull(message = "使用者編號不能為空")
    private Long userId;
    /**
     * 使用者型別
     *
     * 關聯 {@link UserTypeEnum}
     */
    @NotNull(message = "使用者型別不能為空")
    private Integer userType;

    /**
     * 訊息模版標題
     */
    @NotEmpty(message = "訊息模版標題不能為空")
    private String templateTitle;

    /**
     * 點選模板卡片後的跳轉頁面，僅限本小程式內的頁面
     *
     * 支援帶引數，（示例 index?foo=bar ）。該欄位不填則模板無跳轉。
     */
    private String page;

    /**
     * 模板內容的引數
     */
    private Map<String, String> messages;

    public SocialWxaSubscribeMessageSendReqDTO addMessage(String key, String value) {
        if (messages == null) {
            messages = new HashMap<>();
        }
        messages.put(key, value);
        return this;
    }

}
