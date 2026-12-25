package cn.iocoder.yudao.module.member.api.user.dto;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.module.system.enums.common.SexEnum;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 使用者資訊 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class MemberUserRespDTO {

    /**
     * 使用者ID
     */
    private Long id;
    /**
     * 使用者暱稱
     */
    private String nickname;
    /**
     * 個人簡介
     */
    private String introduction;
    /**
     * 帳號狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;
    /**
     * 使用者頭像
     */
    private String avatar;
    /**
     * 手機
     */
    private String mobile;
    /**
     * 信箱
     */
    private String email;
    /**
     * 性別
     *
     * 列舉 {@link SexEnum}
     */
    private Integer sex;
    /**
     * 生日
     */
    private LocalDateTime birthday;
    /**
     * 建立時間（註冊時間）
     */
    private LocalDateTime createTime;

    // ========== 其它資訊 ==========

    /**
     * 會員層級編號
     */
    private Long levelId;

    /**
     * 積分
     */
    private Integer point;

}
