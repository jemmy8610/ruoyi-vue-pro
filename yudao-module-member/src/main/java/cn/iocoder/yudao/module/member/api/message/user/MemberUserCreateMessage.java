package cn.iocoder.yudao.module.member.api.message.user;

import lombok.Data;

import jakarta.validation.constraints.NotNull;

/**
 * 會員使用者建立訊息
 *
 * @author owen
 */
@Data
public class MemberUserCreateMessage {

    /**
     * 使用者編號
     */
    @NotNull(message = "使用者編號不能為空")
    private Long userId;

}
