package cn.iocoder.yudao.module.system.api.user.dto;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import lombok.Data;

import java.util.Set;

/**
 * Admin 使用者 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class AdminUserRespDTO {

    /**
     * 使用者ID
     */
    private Long id;
    /**
     * 使用者帳號
     */
    private String username;
    /**
     * 使用者暱稱
     */
    private String nickname;
    /**
     * 帳號狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;

    /**
     * 部門ID
     */
    private Long deptId;
    /**
     * 崗位編號陣列
     */
    private Set<Long> postIds;
    /**
     * 手機號碼
     */
    private String mobile;
    /**
     * 使用者信箱
     */
    private String email;
    /**
     * 使用者性別
     */
    private Integer sex;
    /**
     * 使用者頭像
     */
    private String avatar;

}
