package cn.iocoder.yudao.module.system.service.auth;

import cn.hutool.core.lang.Pair;
import cn.hutool.crypto.digest.DigestUtil;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.system.controller.admin.auth.vo.AuthQrcodeCreateRespVO;
import cn.iocoder.yudao.module.system.controller.admin.auth.vo.AuthQrcodePollReqVO;
import cn.iocoder.yudao.module.system.dal.redis.auth.AdminAuthQrcodeRedisDAO;
import cn.iocoder.yudao.module.system.enums.auth.AuthQrcodeStatusEnum;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomLongId;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * {@link AdminAuthQrcodeServiceImpl} 的單元測試類
 *
 * @author 芋道原始碼
 */
@Import(AdminAuthQrcodeServiceImpl.class)
public class AdminAuthQrcodeServiceImplTest extends BaseDbUnitTest {

    @Resource
    private AdminAuthQrcodeServiceImpl authQrcodeService;
    @MockitoBean
    private AdminAuthQrcodeRedisDAO authQrcodeRedisDAO;

    @Test
    public void testCreateAuthQrcode() {
        // 呼叫
        AuthQrcodeCreateRespVO result = authQrcodeService.createAuthQrcode();
        // 驗證：QR Code不包含領取憑證，Redis 只儲存憑證摘要。
        assertTrue(result.getQrcodeId().matches("[a-f0-9]{32}"));
        assertTrue(result.getSecret().matches("[a-f0-9]{32}"));
        assertNotEquals(result.getQrcodeId(), result.getSecret());
        assertFalse(result.getQrContent().contains(result.getSecret()));
        assertEquals("YuDaoLogin:" + result.getQrcodeId(), result.getQrContent());
        assertEquals(180, result.getExpiresIn());
        verify(authQrcodeRedisDAO).create(result.getQrcodeId(), DigestUtil.sha256Hex(result.getSecret()));
    }

    @Test
    public void testConfirmAuthQrcode() {
        // 準備引數
        String qrcodeId = randomString();
        Long userId = randomLongId();

        // 呼叫
        authQrcodeService.confirmAuthQrcode(qrcodeId, userId);
        // 驗證
        verify(authQrcodeRedisDAO).confirm(qrcodeId, userId);
    }

    @Test
    public void testPollAuthQrcode() {
        // 準備引數與 mock
        AuthQrcodePollReqVO reqVO = new AuthQrcodePollReqVO().setSecret(randomString());
        reqVO.setQrcodeId(randomString());
        Pair<AuthQrcodeStatusEnum, Long> expected = Pair.of(AuthQrcodeStatusEnum.CONFIRMED, randomLongId());
        when(authQrcodeRedisDAO.poll(reqVO.getQrcodeId(), DigestUtil.sha256Hex(reqVO.getSecret())))
                .thenReturn(expected);

        // 呼叫
        Pair<AuthQrcodeStatusEnum, Long> result = authQrcodeService.pollAuthQrcode(reqVO);
        // 驗證：領取時同樣使用摘要，不把原始憑證傳入 Redis。
        assertEquals(expected, result);
        verify(authQrcodeRedisDAO).poll(reqVO.getQrcodeId(), DigestUtil.sha256Hex(reqVO.getSecret()));
    }

}
