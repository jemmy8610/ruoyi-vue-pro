package cn.iocoder.yudao.module.member.api.point;

import cn.iocoder.yudao.module.member.enums.point.MemberPointBizTypeEnum;

import jakarta.validation.constraints.Min;

/**
 * 使用者積分的 API 介面
 *
 * @author owen
 */
public interface MemberPointApi {

    /**
     * 增加使用者積分
     *
     * @param userId  使用者編號
     * @param point   積分
     * @param bizType 業務型別 {@link MemberPointBizTypeEnum}
     * @param bizId   業務編號
     */
    void addPoint(Long userId, @Min(value = 1L, message = "積分必須是正數") Integer point,
                  Integer bizType, String bizId);

    /**
     * 減少使用者積分
     *
     * @param userId  使用者編號
     * @param point   積分
     * @param bizType 業務型別 {@link MemberPointBizTypeEnum}
     * @param bizId   業務編號
     */
    void reducePoint(Long userId, @Min(value = 1L, message = "積分必須是正數") Integer point,
                     Integer bizType, String bizId);

}
