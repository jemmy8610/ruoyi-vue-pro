package cn.iocoder.yudao.module.system.service.oauth2;

import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.system.controller.admin.oauth2.vo.client.OAuth2ClientPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.oauth2.vo.client.OAuth2ClientSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.oauth2.OAuth2ClientDO;
import cn.iocoder.yudao.module.system.dal.mysql.oauth2.OAuth2ClientMapper;
import cn.iocoder.yudao.module.system.enums.oauth2.OAuth2GrantTypeEnum;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.context.annotation.Import;

import jakarta.annotation.Resource;
import java.util.Arrays;
import java.util.Collections;

import static cn.iocoder.yudao.framework.common.util.object.ObjectUtils.cloneIgnoreId;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.*;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

/**
 * {@link OAuth2ClientServiceImpl} 的單元測試類
 *
 * @author 芋道原始碼
 */
@Import(OAuth2ClientServiceImpl.class)
public class OAuth2ClientServiceImplTest extends BaseDbUnitTest {

    @Resource
    private OAuth2ClientServiceImpl oauth2ClientService;

    @Resource
    private OAuth2ClientMapper oauth2ClientMapper;

    @Test
    public void testCreateOAuth2Client_success() {
        // 準備引數
        OAuth2ClientSaveReqVO reqVO = randomPojo(OAuth2ClientSaveReqVO.class, o -> {
            o.setLogo(randomString());
            o.setStatus(randomCommonStatus());
            o.setAuthorizedGrantTypes(Collections.singletonList(OAuth2GrantTypeEnum.PASSWORD.getGrantType()));
        }).setId(null); // 防止 id 被賦值

        // 呼叫
        Long oauth2ClientId = oauth2ClientService.createOAuth2Client(reqVO);
        // 斷言
        assertNotNull(oauth2ClientId);
        // 驗證記錄的屬性是否正確
        OAuth2ClientDO oAuth2Client = oauth2ClientMapper.selectById(oauth2ClientId);
        assertPojoEquals(reqVO, oAuth2Client, "id");
    }

    @Test
    public void testUpdateOAuth2Client_success() {
        // 準備引數
        Long id = randomLongId();
        OAuth2ClientSaveReqVO reqVO = randomPojo(OAuth2ClientSaveReqVO.class, o -> {
            o.setId(id); // 設定更新的 ID
            o.setLogo(randomString());
            o.setStatus(randomCommonStatus());
            o.setAuthorizedGrantTypes(Collections.singletonList(OAuth2GrantTypeEnum.PASSWORD.getGrantType()));
        });
        // mock 資料：先插入出一條存在的資料
        oauth2ClientMapper.insert(randomPojo(OAuth2ClientDO.class, o -> o.setId(id)));

        // 呼叫
        oauth2ClientService.updateOAuth2Client(reqVO);
        // 斷言：驗證是否更新正確
        OAuth2ClientDO oAuth2Client = oauth2ClientMapper.selectById(id); // 取得最新的
        assertPojoEquals(reqVO, oAuth2Client);
    }

    @Test
    public void testUpdateOAuth2Client_notExists() {
        // 準備引數
        OAuth2ClientSaveReqVO reqVO = randomPojo(OAuth2ClientSaveReqVO.class);

        // 呼叫, 並斷言異常
        assertServiceException(() -> oauth2ClientService.updateOAuth2Client(reqVO), OAUTH2_CLIENT_NOT_EXISTS);
    }

    @Test
    public void testDeleteOAuth2Client_success() {
        // mock 資料
        OAuth2ClientDO dbOAuth2Client = randomPojo(OAuth2ClientDO.class);
        oauth2ClientMapper.insert(dbOAuth2Client);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbOAuth2Client.getId();

        // 呼叫
        oauth2ClientService.deleteOAuth2Client(id);
        // 驗證資料不存在了
        assertNull(oauth2ClientMapper.selectById(id));
    }

    @Test
    public void testDeleteOAuth2Client_notExists() {
        // 準備引數
        Long id = randomLongId();

        // 呼叫, 並斷言異常
        assertServiceException(() -> oauth2ClientService.deleteOAuth2Client(id), OAUTH2_CLIENT_NOT_EXISTS);
    }

    @Test
    public void testValidateClientIdExists_withId() {
        // 準備引數
        Long id = randomLongId();
        String clientId = "tudou";
        // mock 資料
        OAuth2ClientDO client = randomPojo(OAuth2ClientDO.class).setClientId("tudou");
        oauth2ClientMapper.insert(client);

        // 呼叫，不會報錯
        assertServiceException(() -> oauth2ClientService.validateClientIdExists(id, clientId), OAUTH2_CLIENT_EXISTS);
    }

    @Test
    public void testValidateClientIdExists_noId() {
        // 準備引數
        String clientId = "tudou";
        // mock 資料
        OAuth2ClientDO client = randomPojo(OAuth2ClientDO.class).setClientId("tudou");
        oauth2ClientMapper.insert(client);

        // 呼叫，不會報錯
        assertServiceException(() -> oauth2ClientService.validateClientIdExists(null, clientId), OAUTH2_CLIENT_EXISTS);
    }

    @Test
    public void testGetOAuth2Client() {
        // mock 資料
        OAuth2ClientDO clientDO = randomPojo(OAuth2ClientDO.class);
        oauth2ClientMapper.insert(clientDO);
        // 準備引數
        Long id = clientDO.getId();

        // 呼叫，並斷言
        OAuth2ClientDO dbClientDO = oauth2ClientService.getOAuth2Client(id);
        assertPojoEquals(clientDO, dbClientDO);
    }

    @Test
    public void testGetOAuth2ClientFromCache() {
        // mock 資料
        OAuth2ClientDO clientDO = randomPojo(OAuth2ClientDO.class);
        oauth2ClientMapper.insert(clientDO);
        // 準備引數
        String clientId = clientDO.getClientId();

        // 呼叫，並斷言
        OAuth2ClientDO dbClientDO = oauth2ClientService.getOAuth2ClientFromCache(clientId);
        assertPojoEquals(clientDO, dbClientDO);
    }

    @Test
    public void testGetOAuth2ClientPage() {
        // 準備引數
        OAuth2ClientPageReqVO reqVO = new OAuth2ClientPageReqVO();
        reqVO.setName("龍");
        reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus());
        // mock 資料
        OAuth2ClientDO dbOAuth2Client = randomPojo(OAuth2ClientDO.class, o -> { // 等會查詢到
            o.setName("潛龍");
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
        });
        oauth2ClientMapper.insert(dbOAuth2Client);
        // 測試 name 不匹配
        oauth2ClientMapper.insert(cloneIgnoreId(dbOAuth2Client, o -> o.setName("鳳凰")));
        // 測試 status 不匹配
        oauth2ClientMapper.insert(cloneIgnoreId(dbOAuth2Client, o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus())));

        // 呼叫
        PageResult<OAuth2ClientDO> pageResult = oauth2ClientService.getOAuth2ClientPage(reqVO);
        // 斷言
        assertEquals(1, pageResult.getTotal());
        assertEquals(1, pageResult.getList().size());
        assertPojoEquals(dbOAuth2Client, pageResult.getList().get(0));
    }

    @Test
    public void testValidateOAuth2ClientFromCache() {
        try (MockedStatic<SpringUtil> springUtilMockedStatic = mockStatic(SpringUtil.class)) {
            springUtilMockedStatic.when(() -> SpringUtil.getBean(eq(OAuth2ClientServiceImpl.class)))
                    .thenReturn(oauth2ClientService);

            // mock 方法
            OAuth2ClientDO client = randomPojo(OAuth2ClientDO.class).setClientId("default")
                    .setStatus(CommonStatusEnum.ENABLE.getStatus());
            oauth2ClientMapper.insert(client);
            OAuth2ClientDO client02 = randomPojo(OAuth2ClientDO.class).setClientId("disable")
                    .setStatus(CommonStatusEnum.DISABLE.getStatus());
            oauth2ClientMapper.insert(client02);

            // 呼叫，並斷言
            assertServiceException(() -> oauth2ClientService.validateOAuth2ClientFromCache(randomString(),
                    null, null, null, null), OAUTH2_CLIENT_NOT_EXISTS);
            assertServiceException(() -> oauth2ClientService.validateOAuth2ClientFromCache("disable",
                    null, null, null, null), OAUTH2_CLIENT_DISABLE);
            assertServiceException(() -> oauth2ClientService.validateOAuth2ClientFromCache("default",
                    randomString(), null, null, null), OAUTH2_CLIENT_CLIENT_SECRET_ERROR);
            assertServiceException(() -> oauth2ClientService.validateOAuth2ClientFromCache("default",
                    null, randomString(), null, null), OAUTH2_CLIENT_AUTHORIZED_GRANT_TYPE_NOT_EXISTS);
            assertServiceException(() -> oauth2ClientService.validateOAuth2ClientFromCache("default",
                    null, null, Collections.singleton(randomString()), null), OAUTH2_CLIENT_SCOPE_OVER);
            assertServiceException(() -> oauth2ClientService.validateOAuth2ClientFromCache("default",
                    null, null, null, "test"), OAUTH2_CLIENT_REDIRECT_URI_NOT_MATCH, "test");
            // 成功呼叫（1：引數完整）
            OAuth2ClientDO result = oauth2ClientService.validateOAuth2ClientFromCache(client.getClientId(), client.getSecret(),
                    client.getAuthorizedGrantTypes().get(0), client.getScopes(), client.getRedirectUris().get(0));
            assertPojoEquals(client, result);
            // 成功呼叫（2：只有 clientId 引數）
            result = oauth2ClientService.validateOAuth2ClientFromCache(client.getClientId());
            assertPojoEquals(client, result);
        }
    }

    @Test
    public void testValidateOAuth2ClientFromCache_redirectUriExactMatch() {
        try (MockedStatic<SpringUtil> springUtilMockedStatic = mockStatic(SpringUtil.class)) {
            springUtilMockedStatic.when(() -> SpringUtil.getBean(eq(OAuth2ClientServiceImpl.class)))
                    .thenReturn(oauth2ClientService);

            // mock 方法
            OAuth2ClientDO client = randomPojo(OAuth2ClientDO.class).setClientId("default")
                    .setStatus(CommonStatusEnum.ENABLE.getStatus())
                    .setRedirectUris(Arrays.asList("https://sso.iocoder.cn", "https://www.iocoder.cn/callback"));
            oauth2ClientMapper.insert(client);

            // 成功呼叫：與註冊的回撥地址完全一致
            assertPojoEquals(client, oauth2ClientService.validateOAuth2ClientFromCache("default",
                    null, null, null, "https://sso.iocoder.cn"));
            assertPojoEquals(client, oauth2ClientService.validateOAuth2ClientFromCache("default",
                    null, null, null, "https://www.iocoder.cn/callback"));
            // 失敗呼叫：host 字首、userinfo、埠、路徑、query、fragment 等混淆
            for (String redirectUri : Arrays.asList(
                    "https://sso.iocoder.cn.evil.com",
                    "https://sso.iocoder.cn@evil.com",
                    "https://sso.iocoder.cn:8443",
                    "https://sso.iocoder.cn/",
                    "https://sso.iocoder.cn/evil",
                    "https://www.iocoder.cn/callback/../evil",
                    "https://www.iocoder.cn/callbackx",
                    "https://www.iocoder.cn/callback?next=https://evil.com",
                    "https://www.iocoder.cn/callback#evil",
                    "HTTPS://WWW.IOCODER.CN/callback")) {
                assertServiceException(() -> oauth2ClientService.validateOAuth2ClientFromCache("default",
                        null, null, null, redirectUri), OAUTH2_CLIENT_REDIRECT_URI_NOT_MATCH, redirectUri);
            }
        }
    }

}
