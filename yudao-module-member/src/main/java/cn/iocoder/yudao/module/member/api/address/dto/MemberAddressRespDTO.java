package cn.iocoder.yudao.module.member.api.address.dto;

import lombok.Data;

/**
 * 使用者收件地址 Response DTO
 *
 * @author 芋道原始碼
 */
@Data
public class MemberAddressRespDTO {

    /**
     * 編號
     */
    private Long id;
    /**
     * 使用者編號
     */
    private Long userId;
    /**
     * 收件人名稱
     */
    private String name;
    /**
     * 手機號碼
     */
    private String mobile;
    /**
     * 地區編號
     */
    private Integer areaId;
    /**
     * 收件詳細地址
     */
    private String detailAddress;
    /**
     * 是否預設
     */
    private Boolean defaultStatus;

}
