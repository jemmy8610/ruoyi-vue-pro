package cn.iocoder.yudao.module.system.api.social.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 社交使用者 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SocialUserRespDTO {

    /**
     * 社交使用者的 openid
     */
    private String openid;
    /**
     * 社交使用者的暱稱
     */
    private String nickname;
    /**
     * 社交使用者的頭像
     */
    private String avatar;

    /**
     * 關聯的使用者編號
     */
    private Long userId;

}
