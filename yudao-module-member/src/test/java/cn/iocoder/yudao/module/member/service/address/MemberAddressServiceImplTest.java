package cn.iocoder.yudao.module.member.service.address;

import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.member.controller.app.address.vo.AppAddressCreateReqVO;
import cn.iocoder.yudao.module.member.controller.app.address.vo.AppAddressUpdateReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.address.MemberAddressDO;
import cn.iocoder.yudao.module.member.dal.mysql.address.MemberAddressMapper;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;

import jakarta.annotation.Resource;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomLongId;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomPojo;
import static cn.iocoder.yudao.module.member.enums.ErrorCodeConstants.ADDRESS_NOT_EXISTS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link AddressServiceImpl} 的單元測試類
 *
 * @author 芋道原始碼
 */
@Import(AddressServiceImpl.class)
public class MemberAddressServiceImplTest extends BaseDbUnitTest {

    @Resource
    private AddressServiceImpl addressService;

    @Resource
    private MemberAddressMapper addressMapper;

    @Test
    public void testCreateAddress_success() {
        // 準備引數
        AppAddressCreateReqVO reqVO = randomPojo(AppAddressCreateReqVO.class);

        // 呼叫
        Long addressId = addressService.createAddress(randomLongId(), reqVO);
        // 斷言
        assertNotNull(addressId);
        MemberAddressDO address = addressMapper.selectById(addressId);
        assertPojoEquals(reqVO, address);
    }

    @Test
    public void testUpdateAddress_success() {
        // mock 資料
        MemberAddressDO dbAddress = randomPojo(MemberAddressDO.class);
        addressMapper.insert(dbAddress);// @Sql: 先插入出一條存在的資料
        // 準備引數
        AppAddressUpdateReqVO reqVO = randomPojo(AppAddressUpdateReqVO.class, o -> {
            o.setId(dbAddress.getId()); // 設定更新的 ID
        });

        // 呼叫
        addressService.updateAddress(dbAddress.getUserId(), reqVO);
        // 斷言
        MemberAddressDO address = addressMapper.selectById(reqVO.getId()); // 取得最新的
        assertPojoEquals(reqVO, address);
    }

    @Test
    public void testUpdateAddress_notExists() {
        // 準備引數
        AppAddressUpdateReqVO reqVO = randomPojo(AppAddressUpdateReqVO.class);

        // 呼叫，並斷言異常
        assertServiceException(() -> addressService.updateAddress(randomLongId(), reqVO), ADDRESS_NOT_EXISTS);
    }

    @Test
    public void testDeleteAddress_success() {
        // mock 資料
        MemberAddressDO dbAddress = randomPojo(MemberAddressDO.class);
        addressMapper.insert(dbAddress);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbAddress.getId();

        // 呼叫
        addressService.deleteAddress(dbAddress.getUserId(), id);
        // 斷言：資料已經被刪除
        assertNull(addressMapper.selectById(id));
    }

    @Test
    public void testDeleteAddress_notExists() {
        // 準備引數
        Long id = randomLongId();

        // 呼叫，並斷言異常
        assertServiceException(() -> addressService.deleteAddress(randomLongId(), id), ADDRESS_NOT_EXISTS);
    }

    @Test
    public void testCreateAddress_defaultStatus() {
        // mock 資料（目前使用者：一個預設地址、一個非預設地址；另一個使用者：一個預設地址）
        Long userId = randomLongId();
        MemberAddressDO defaultAddress = insertAddress(userId, true);
        MemberAddressDO normalAddress = insertAddress(userId, false);
        MemberAddressDO otherUserAddress = insertAddress(userId + 1, true);
        // 準備引數
        AppAddressCreateReqVO reqVO = randomPojo(AppAddressCreateReqVO.class, o -> o.setDefaultStatus(true));

        // 呼叫
        Long addressId = addressService.createAddress(userId, reqVO);
        // 斷言：新地址是預設地址，原來的預設地址改成非預設
        assertTrue(addressMapper.selectById(addressId).getDefaultStatus());
        assertFalse(addressMapper.selectById(defaultAddress.getId()).getDefaultStatus());
        assertFalse(addressMapper.selectById(normalAddress.getId()).getDefaultStatus());
        assertEquals(addressId, addressService.getDefaultUserAddress(userId).getId());
        // 斷言：其它使用者的預設地址不受影響
        assertTrue(addressMapper.selectById(otherUserAddress.getId()).getDefaultStatus());
    }

    @Test
    public void testUpdateAddress_defaultStatus() {
        // mock 資料（目前使用者：一個預設地址、一個非預設地址；另一個使用者：一個預設地址）
        Long userId = randomLongId();
        MemberAddressDO defaultAddress = insertAddress(userId, true);
        MemberAddressDO normalAddress = insertAddress(userId, false);
        MemberAddressDO otherUserAddress = insertAddress(userId + 1, true);
        // 準備引數（把非預設地址改成預設）
        AppAddressUpdateReqVO reqVO = randomPojo(AppAddressUpdateReqVO.class, o -> {
            o.setId(normalAddress.getId());
            o.setDefaultStatus(true);
        });

        // 呼叫
        addressService.updateAddress(userId, reqVO);
        // 斷言：預設地址換成了它
        assertTrue(addressMapper.selectById(normalAddress.getId()).getDefaultStatus());
        assertFalse(addressMapper.selectById(defaultAddress.getId()).getDefaultStatus());
        // 斷言：其它使用者的預設地址不受影響
        assertTrue(addressMapper.selectById(otherUserAddress.getId()).getDefaultStatus());
    }

    @Test
    public void testUpdateAddress_otherUser() {
        // mock 資料
        MemberAddressDO dbAddress = insertAddress(randomLongId(), false);
        // 準備引數（另一個使用者，拿著別人的地址編號）
        Long otherUserId = dbAddress.getUserId() + 1;
        AppAddressUpdateReqVO reqVO = randomPojo(AppAddressUpdateReqVO.class, o -> o.setId(dbAddress.getId()));

        // 呼叫，並斷言異常
        assertServiceException(() -> addressService.updateAddress(otherUserId, reqVO), ADDRESS_NOT_EXISTS);
        // 斷言：地址沒有被修改
        MemberAddressDO address = addressMapper.selectById(dbAddress.getId());
        assertEquals(dbAddress.getUserId(), address.getUserId());
        assertEquals(dbAddress.getName(), address.getName());
        assertEquals(dbAddress.getDetailAddress(), address.getDetailAddress());
    }

    @Test
    public void testDeleteAddress_otherUser() {
        // mock 資料
        MemberAddressDO dbAddress = insertAddress(randomLongId(), false);
        // 準備引數（另一個使用者，拿著別人的地址編號）
        Long otherUserId = dbAddress.getUserId() + 1;

        // 呼叫，並斷言異常
        assertServiceException(() -> addressService.deleteAddress(otherUserId, dbAddress.getId()), ADDRESS_NOT_EXISTS);
        // 斷言：地址沒有被刪除
        assertNotNull(addressMapper.selectById(dbAddress.getId()));
    }

    @Test
    public void testGetAddress_otherUser() {
        // mock 資料
        MemberAddressDO dbAddress = insertAddress(randomLongId(), false);

        // 呼叫
        MemberAddressDO address = addressService.getAddress(dbAddress.getUserId(), dbAddress.getId());
        MemberAddressDO otherUserAddress = addressService.getAddress(dbAddress.getUserId() + 1, dbAddress.getId());
        // 斷言：自己能查到，別的使用者查不到
        assertNotNull(address);
        assertNull(otherUserAddress);
    }

    // ========== 私有方法 ==========

    private MemberAddressDO insertAddress(Long userId, Boolean defaultStatus) {
        MemberAddressDO address = randomPojo(MemberAddressDO.class,
                o -> o.setUserId(userId).setDefaultStatus(defaultStatus));
        addressMapper.insert(address);
        return address;
    }

}
