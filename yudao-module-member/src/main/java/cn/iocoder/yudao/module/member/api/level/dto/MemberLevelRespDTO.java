package cn.iocoder.yudao.module.member.api.level.dto;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import lombok.Data;

/**
 * 會員等級 Resp DTO
 *
 * @author 芋道原始碼
 */
@Data
public class MemberLevelRespDTO {

    /**
     * 編號
     */
    private Long id;
    /**
     * 等級名稱
     */
    private String name;
    /**
     * 等級
     */
    private Integer level;
    /**
     * 升級經驗
     */
    private Integer experience;
    /**
     * 享受折扣
     */
    private Integer discountPercent;
    /**
     * 狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;

}
