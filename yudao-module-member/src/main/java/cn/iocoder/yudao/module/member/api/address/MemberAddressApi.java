package cn.iocoder.yudao.module.member.api.address;

import cn.iocoder.yudao.module.member.api.address.dto.MemberAddressRespDTO;

/**
 * 使用者收件地址 API 介面
 *
 * @author 芋道原始碼
 */
public interface MemberAddressApi {

    /**
     * 獲得使用者收件地址
     *
     * @param id 收件地址編號
     * @param userId 使用者編號
     * @return 使用者收件地址
     */
    MemberAddressRespDTO getAddress(Long id, Long userId);

    /**
     * 獲得使用者預設收件地址
     *
     * @param userId 使用者編號
     * @return 使用者收件地址
     */
    MemberAddressRespDTO getDefaultAddress(Long userId);

}
