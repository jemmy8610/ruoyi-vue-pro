package cn.iocoder.yudao.module.member.service.address;

import cn.iocoder.yudao.module.member.controller.app.address.vo.AppAddressCreateReqVO;
import cn.iocoder.yudao.module.member.controller.app.address.vo.AppAddressUpdateReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.address.MemberAddressDO;

import jakarta.validation.Valid;
import java.util.List;

/**
 * 使用者收件地址 Service 介面
 *
 * @author 芋道原始碼
 */
public interface AddressService {

    /**
     * 建立使用者收件地址
     *
     *
     * @param userId 使用者編號
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createAddress(Long userId, @Valid AppAddressCreateReqVO createReqVO);

    /**
     * 更新使用者收件地址
     *
     * @param userId 使用者編號
     * @param updateReqVO 更新資訊
     */
    void updateAddress(Long userId, @Valid AppAddressUpdateReqVO updateReqVO);

    /**
     * 刪除使用者收件地址
     *
     * @param userId 使用者編號
     * @param id 編號
     */
    void deleteAddress(Long userId, Long id);

    /**
     * 獲得使用者收件地址
     *
     * @param userId 使用者編號
     * @param id 編號
     * @return 使用者收件地址
     */
    MemberAddressDO getAddress(Long userId, Long id);

    /**
     * 獲得使用者收件地址列表
     *
     * @param userId 使用者編號
     * @return 使用者收件地址列表
     */
    List<MemberAddressDO> getAddressList(Long userId);

    /**
     * 獲得使用者預設的收件地址
     *
     * @param userId 使用者編號
     * @return 使用者收件地址
     */
    MemberAddressDO getDefaultUserAddress(Long userId);

}
