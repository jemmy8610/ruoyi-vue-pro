package cn.iocoder.yudao.module.system.api.message.user;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 管理員使用者資料（暱稱 / 頭像）變更訊息
 * <p>
 * 僅當 nickname 或 avatar 真的發生變化時才傳送；訂閱方據此做下游分發，
 * 例如 IM 模組向該使用者的所有好友推送 FRIEND_INFO_UPDATED 通知
 *
 * @author 芋道原始碼
 */
@Data
public class AdminUserProfileUpdateMessage {

    /**
     * 使用者編號
     */
    @NotNull(message = "使用者編號不能為空")
    private Long userId;
    /**
     * 變更後的暱稱（無變更時為 null）
     */
    private String nickname;
    /**
     * 變更後的頭像（無變更時為 null）
     */
    private String avatar;

}
