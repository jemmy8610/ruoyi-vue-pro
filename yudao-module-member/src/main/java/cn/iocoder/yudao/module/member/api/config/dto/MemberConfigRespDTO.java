package cn.iocoder.yudao.module.member.api.config.dto;

import lombok.Data;

/**
 * 會員設定 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class MemberConfigRespDTO {

    /**
     * 積分抵扣開關
     */
    private Boolean pointTradeDeductEnable;
    /**
     * 積分抵扣，單位：分
     * <p>
     * 1 積分抵扣多少分
     */
    private Integer pointTradeDeductUnitPrice;
    /**
     * 積分抵扣最大值
     */
    private Integer pointTradeDeductMaxPrice;
    /**
     * 1 元贈送多少分
     */
    private Integer pointTradeGivePoint;

}
