package cn.iocoder.yudao.module.system.service.mail;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.system.controller.admin.mail.vo.account.MailAccountPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.mail.vo.account.MailAccountSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.mail.MailAccountDO;
import cn.iocoder.yudao.module.system.dal.mysql.mail.MailAccountMapper;
import jakarta.annotation.Resource;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertMap;
import static cn.iocoder.yudao.framework.common.util.object.ObjectUtils.cloneIgnoreId;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.*;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.MAIL_ACCOUNT_NOT_EXISTS;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * {@link MailAccountServiceImpl} 的單元測試類
 *
 * @author 芋道原始碼
 */
@Import(MailAccountServiceImpl.class)
public class MailAccountServiceImplTest extends BaseDbUnitTest {

    @Resource
    private MailAccountServiceImpl mailAccountService;

    @Resource
    private MailAccountMapper mailAccountMapper;

    @MockitoBean
    private MailTemplateService mailTemplateService;

    @Test
    public void testCreateMailAccount_success() {
        // 準備引數
        MailAccountSaveReqVO reqVO = randomPojo(MailAccountSaveReqVO.class, o -> o.setMail(randomEmail()))
                .setId(null); // 防止 id 被賦值

        // 呼叫
        Long mailAccountId = mailAccountService.createMailAccount(reqVO);
        // 斷言
        assertNotNull(mailAccountId);
        // 驗證記錄的屬性是否正確
        MailAccountDO mailAccount = mailAccountMapper.selectById(mailAccountId);
        assertPojoEquals(reqVO, mailAccount, "id");
    }

    @Test
    public void testUpdateMailAccount_success() {
        // mock 資料
        MailAccountDO dbMailAccount = randomPojo(MailAccountDO.class);
        mailAccountMapper.insert(dbMailAccount);// @Sql: 先插入出一條存在的資料
        // 準備引數
        MailAccountSaveReqVO reqVO = randomPojo(MailAccountSaveReqVO.class, o -> {
            o.setId(dbMailAccount.getId()); // 設定更新的 ID
            o.setMail(randomEmail());
        });

        // 呼叫
        mailAccountService.updateMailAccount(reqVO);
        // 驗證是否更新正確
        MailAccountDO mailAccount = mailAccountMapper.selectById(reqVO.getId()); // 取得最新的
        assertPojoEquals(reqVO, mailAccount);
    }

    @Test
    public void testUpdateMailAccount_timeout() {
        // 準備引數：新增讀取超時為 10000 毫秒的帳號
        MailAccountSaveReqVO reqVO = randomPojo(MailAccountSaveReqVO.class, o -> o.setMail(randomEmail())
                .setTimeout(10000)).setId(null);
        Long id = mailAccountService.createMailAccount(reqVO);
        assertEquals(10000, mailAccountService.getMailAccount(id).getTimeout());

        // 呼叫：改回 0，表示不限制
        mailAccountService.updateMailAccount(reqVO.setId(id).setTimeout(0));
        // 斷言
        assertEquals(0, mailAccountService.getMailAccount(id).getTimeout());
    }

    @Test
    public void testMailAccountSaveReqVO_timeoutConstraints() {
        // 準備引數
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        MailAccountSaveReqVO reqVO = randomPojo(MailAccountSaveReqVO.class, o -> o.setMail(randomEmail()));

        // 斷言：0 與 65535 為有效邊界
        assertTrue(validator.validateProperty(reqVO.setTimeout(0), "timeout").isEmpty());
        assertTrue(validator.validateProperty(reqVO.setTimeout(65535), "timeout").isEmpty());
        // 斷言：為空、小於 0、大於 65535 均不透過
        assertFalse(validator.validateProperty(reqVO.setTimeout(null), "timeout").isEmpty());
        assertFalse(validator.validateProperty(reqVO.setTimeout(-1), "timeout").isEmpty());
        assertFalse(validator.validateProperty(reqVO.setTimeout(65536), "timeout").isEmpty());
    }

    @Test
    public void testUpdateMailAccount_notExists() {
        // 準備引數
        MailAccountSaveReqVO reqVO = randomPojo(MailAccountSaveReqVO.class);

        // 呼叫, 並斷言異常
        assertServiceException(() -> mailAccountService.updateMailAccount(reqVO), MAIL_ACCOUNT_NOT_EXISTS);
    }

    @Test
    public void testDeleteMailAccount_success() {
        // mock 資料
        MailAccountDO dbMailAccount = randomPojo(MailAccountDO.class);
        mailAccountMapper.insert(dbMailAccount);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbMailAccount.getId();
        // mock 方法（無關聯範本）
        when(mailTemplateService.getMailTemplateCountByAccountId(eq(id))).thenReturn(0L);

        // 呼叫
        mailAccountService.deleteMailAccount(id);
        // 驗證資料不存在了
        assertNull(mailAccountMapper.selectById(id));
    }

    @Test
    public void testGetMailAccountFromCache() {
        // mock 資料
        MailAccountDO dbMailAccount = randomPojo(MailAccountDO.class);
        mailAccountMapper.insert(dbMailAccount);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbMailAccount.getId();

        // 呼叫
        MailAccountDO mailAccount = mailAccountService.getMailAccountFromCache(id);
        // 斷言
        assertPojoEquals(dbMailAccount, mailAccount);
    }

    @Test
    public void testDeleteMailAccount_notExists() {
        // 準備引數
        Long id = randomLongId();

        // 呼叫, 並斷言異常
        assertServiceException(() -> mailAccountService.deleteMailAccount(id), MAIL_ACCOUNT_NOT_EXISTS);
    }

    @Test
    public void testGetMailAccountPage() {
        // 準備引數
        MailAccountPageReqVO reqVO = new MailAccountPageReqVO();
        reqVO.setMail("768");
        reqVO.setUsername("yu");
        // mock 資料
        MailAccountDO dbMailAccount = randomPojo(MailAccountDO.class, o -> { // 等會查詢到
            o.setMail("768@qq.com");
            o.setUsername("yunai");
        });
        mailAccountMapper.insert(dbMailAccount);
        // 測試 mail 不匹配
        mailAccountMapper.insert(cloneIgnoreId(dbMailAccount, o -> o.setMail("788@qq.com")));
        // 測試 username 不匹配
        mailAccountMapper.insert(cloneIgnoreId(dbMailAccount, o -> o.setUsername("tudou")));

        // 呼叫
        PageResult<MailAccountDO> pageResult = mailAccountService.getMailAccountPage(reqVO);
        // 斷言
        assertEquals(1, pageResult.getTotal());
        assertEquals(1, pageResult.getList().size());
        assertPojoEquals(dbMailAccount, pageResult.getList().get(0));
    }

    @Test
    public void testGetMailAccount() {
        // mock 資料
        MailAccountDO dbMailAccount = randomPojo(MailAccountDO.class);
        mailAccountMapper.insert(dbMailAccount);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbMailAccount.getId();

        // 呼叫
        MailAccountDO mailAccount = mailAccountService.getMailAccount(id);
        // 斷言
        assertPojoEquals(dbMailAccount, mailAccount);
    }

    @Test
    public void testGetMailAccountList() {
        // mock 資料
        MailAccountDO dbMailAccount01 = randomPojo(MailAccountDO.class);
        mailAccountMapper.insert(dbMailAccount01);
        MailAccountDO dbMailAccount02 = randomPojo(MailAccountDO.class);
        mailAccountMapper.insert(dbMailAccount02);

        // 呼叫
        List<MailAccountDO> list = mailAccountService.getMailAccountList();
        // 斷言：列表查詢沒有排序，按編號匹配後比較
        assertEquals(2, list.size());
        Map<Long, MailAccountDO> mailAccountMap = convertMap(list, MailAccountDO::getId);
        assertPojoEquals(dbMailAccount01, mailAccountMap.get(dbMailAccount01.getId()));
        assertPojoEquals(dbMailAccount02, mailAccountMap.get(dbMailAccount02.getId()));
    }

}
