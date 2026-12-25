package cn.iocoder.yudao.module.member.service.signin;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.member.controller.admin.signin.vo.config.MemberSignInConfigCreateReqVO;
import cn.iocoder.yudao.module.member.controller.admin.signin.vo.config.MemberSignInConfigUpdateReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.signin.MemberSignInConfigDO;
import cn.iocoder.yudao.module.member.dal.mysql.signin.MemberSignInConfigMapper;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;

import java.util.Arrays;
import java.util.List;

import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.member.enums.ErrorCodeConstants.SIGN_IN_CONFIG_EXISTS;
import static cn.iocoder.yudao.module.member.enums.ErrorCodeConstants.SIGN_IN_CONFIG_NOT_EXISTS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@link MemberSignInConfigServiceImpl} 的單元測試類
 *
 * @author 芋道原始碼
 */
@Import(MemberSignInConfigServiceImpl.class)
public class MemberSignInConfigServiceImplTest extends BaseDbUnitTest {

    @Resource
    private MemberSignInConfigServiceImpl signInConfigService;

    @Resource
    private MemberSignInConfigMapper signInConfigMapper;

    @Test
    public void testCreateSignInConfig_success() {
        // 準備引數
        MemberSignInConfigCreateReqVO reqVO = new MemberSignInConfigCreateReqVO();
        reqVO.setDay(3).setPoint(30).setExperience(3).setStatus(CommonStatusEnum.ENABLE.getStatus());

        // 呼叫
        Long id = signInConfigService.createSignInConfig(reqVO);
        // 斷言
        assertNotNull(id);
        assertPojoEquals(reqVO, signInConfigMapper.selectById(id));
    }

    @Test
    public void testCreateSignInConfig_dayExists() {
        // mock 資料（第 3 天已經有規則）
        insertConfig(3, CommonStatusEnum.ENABLE.getStatus());
        // 準備引數
        MemberSignInConfigCreateReqVO reqVO = new MemberSignInConfigCreateReqVO();
        reqVO.setDay(3).setPoint(50).setExperience(5).setStatus(CommonStatusEnum.ENABLE.getStatus());

        // 呼叫，並斷言異常
        assertServiceException(() -> signInConfigService.createSignInConfig(reqVO), SIGN_IN_CONFIG_EXISTS);
        // 斷言：沒有新增規則
        assertEquals(1, signInConfigMapper.selectCount());
    }

    @Test
    public void testUpdateSignInConfig_sameDay() {
        // mock 資料
        MemberSignInConfigDO dbConfig = insertConfig(3, CommonStatusEnum.ENABLE.getStatus());
        // 準備引數（天數不變，改獎勵和狀態）
        MemberSignInConfigUpdateReqVO reqVO = new MemberSignInConfigUpdateReqVO().setId(dbConfig.getId());
        reqVO.setDay(3).setPoint(50).setExperience(5).setStatus(CommonStatusEnum.DISABLE.getStatus());

        // 呼叫
        signInConfigService.updateSignInConfig(reqVO);
        // 斷言：天數是自己的，不算重複，更新成功
        assertPojoEquals(reqVO, signInConfigMapper.selectById(dbConfig.getId()));
    }

    @Test
    public void testUpdateSignInConfig_dayUsedByOther() {
        // mock 資料（第 2 天、第 3 天各有一條規則）
        MemberSignInConfigDO dbConfig = insertConfig(2, CommonStatusEnum.ENABLE.getStatus());
        insertConfig(3, CommonStatusEnum.ENABLE.getStatus());
        // 準備引數（把第 2 天的規則改成第 3 天）
        MemberSignInConfigUpdateReqVO reqVO = new MemberSignInConfigUpdateReqVO().setId(dbConfig.getId());
        reqVO.setDay(3).setPoint(50).setExperience(5).setStatus(CommonStatusEnum.ENABLE.getStatus());

        // 呼叫，並斷言異常
        assertServiceException(() -> signInConfigService.updateSignInConfig(reqVO), SIGN_IN_CONFIG_EXISTS);
        // 斷言：規則沒有被修改
        MemberSignInConfigDO config = signInConfigMapper.selectById(dbConfig.getId());
        assertEquals(2, config.getDay());
        assertEquals(20, config.getPoint());
    }

    @Test
    public void testUpdateSignInConfig_notExists() {
        // 準備引數
        MemberSignInConfigUpdateReqVO reqVO = new MemberSignInConfigUpdateReqVO().setId(1024L);
        reqVO.setDay(3).setPoint(50).setExperience(5).setStatus(CommonStatusEnum.ENABLE.getStatus());

        // 呼叫，並斷言異常
        assertServiceException(() -> signInConfigService.updateSignInConfig(reqVO), SIGN_IN_CONFIG_NOT_EXISTS);
    }

    @Test
    public void testDeleteSignInConfig_success() {
        // mock 資料
        MemberSignInConfigDO dbConfig = insertConfig(3, CommonStatusEnum.ENABLE.getStatus());
        MemberSignInConfigDO otherConfig = insertConfig(4, CommonStatusEnum.ENABLE.getStatus());

        // 呼叫
        signInConfigService.deleteSignInConfig(dbConfig.getId());
        // 斷言：只刪除這一條
        assertNull(signInConfigMapper.selectById(dbConfig.getId()));
        assertNotNull(signInConfigMapper.selectById(otherConfig.getId()));
    }

    @Test
    public void testDeleteSignInConfig_notExists() {
        // 呼叫，並斷言異常
        assertServiceException(() -> signInConfigService.deleteSignInConfig(1024L), SIGN_IN_CONFIG_NOT_EXISTS);
    }

    @Test
    public void testGetSignInConfigList() {
        // mock 資料（亂序插入，其中第 2 天的規則已關閉）
        insertConfig(3, CommonStatusEnum.ENABLE.getStatus());
        insertConfig(1, CommonStatusEnum.ENABLE.getStatus());
        insertConfig(2, CommonStatusEnum.DISABLE.getStatus());

        // 呼叫：全部規則
        List<MemberSignInConfigDO> list = signInConfigService.getSignInConfigList();
        // 斷言：按簽到天數升序
        assertEquals(Arrays.asList(1, 2, 3), convertList(list, MemberSignInConfigDO::getDay));

        // 呼叫：只要開啟的規則
        list = signInConfigService.getSignInConfigListByStatus(CommonStatusEnum.ENABLE.getStatus());
        // 斷言：不包含已關閉的，按簽到天數升序
        assertEquals(Arrays.asList(1, 3), convertList(list, MemberSignInConfigDO::getDay));
    }

    // ========== 私有方法 ==========

    private MemberSignInConfigDO insertConfig(Integer day, Integer status) {
        MemberSignInConfigDO config = new MemberSignInConfigDO().setDay(day).setPoint(day * 10).setExperience(day)
                .setStatus(status);
        signInConfigMapper.insert(config);
        return config;
    }

}
