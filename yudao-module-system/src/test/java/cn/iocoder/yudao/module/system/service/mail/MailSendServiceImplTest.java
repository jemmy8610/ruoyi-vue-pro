package cn.iocoder.yudao.module.system.service.mail;

import cn.hutool.core.exceptions.ExceptionUtil;
import cn.hutool.core.map.MapUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.framework.test.core.util.RandomUtils;
import cn.iocoder.yudao.module.system.dal.dataobject.mail.MailAccountDO;
import cn.iocoder.yudao.module.system.dal.dataobject.mail.MailTemplateDO;
import cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO;
import cn.iocoder.yudao.module.system.mq.message.mail.MailSendMessage;
import cn.iocoder.yudao.module.system.mq.producer.mail.MailProducer;
import cn.iocoder.yudao.module.system.service.member.MemberService;
import cn.iocoder.yudao.module.system.service.user.AdminUserService;
import org.assertj.core.util.Lists;
import org.dromara.hutool.extra.mail.MailAccount;
import org.dromara.hutool.extra.mail.MailUtil;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;

import java.io.File;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

import static cn.hutool.core.util.RandomUtil.randomEle;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.*;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class MailSendServiceImplTest extends BaseMockitoUnitTest {

    @InjectMocks
    private MailSendServiceImpl mailSendService;

    @Mock
    private AdminUserService adminUserService;
    @Mock
    private MemberService memberService;
    @Mock
    private MailAccountService mailAccountService;
    @Mock
    private MailTemplateService mailTemplateService;
    @Mock
    private MailLogService mailLogService;
    @Mock
    private MailProducer mailProducer;

    @Test
    public void testSendSingleMail_success() {
        // 準備引數
        Long userId = randomLongId();
        String templateCode = RandomUtils.randomString();
        Map<String, Object> templateParams = MapUtil.<String, Object>builder().put("code", "1234")
                .put("op", "login").build();
        Collection<String> toMails = Lists.newArrayList("admin@test.com");
        Collection<String> ccMails = Lists.newArrayList("cc@test.com");
        Collection<String> bccMails = Lists.newArrayList("bcc@test.com");
        // mock adminUserService 的方法
        AdminUserDO user = randomPojo(AdminUserDO.class, o -> o.setEmail("admin@example.com"));
        when(adminUserService.getUser(eq(userId))).thenReturn(user);

        // mock MailTemplateService 的方法
        MailTemplateDO template = randomPojo(MailTemplateDO.class, o -> {
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
            o.setTitle("{op} 驗證碼");
            o.setContent("驗證碼為{code}, 操作為{op}");
            o.setParams(Lists.newArrayList("code", "op"));
        });
        when(mailTemplateService.getMailTemplateByCodeFromCache(eq(templateCode))).thenReturn(template);
        String content = RandomUtils.randomString();
        when(mailTemplateService.formatMailTemplateContent(eq(template.getContent()), eq(templateParams)))
                .thenReturn(content);
        // mock MailAccountService 的方法
        MailAccountDO account = randomPojo(MailAccountDO.class);
        when(mailAccountService.getMailAccountFromCache(eq(template.getAccountId()))).thenReturn(account);
        // mock MailLogService 的方法
        Long mailLogId = randomLongId();
        when(mailLogService.createMailLog(eq(userId), eq(UserTypeEnum.ADMIN.getValue()),
                argThat(toMailSet -> toMailSet.contains(user.getEmail()) && toMailSet.contains("admin@test.com")),
                argThat(ccMailSet -> ccMailSet.contains("cc@test.com")),
                argThat(bccMailSet -> bccMailSet.contains("bcc@test.com")),
                eq(account), eq(template), eq(content), eq(templateParams), eq(true))).thenReturn(mailLogId);

        // 呼叫
        Long resultMailLogId = mailSendService.sendSingleMail(toMails, ccMails, bccMails, userId,
                UserTypeEnum.ADMIN.getValue(), templateCode, templateParams, (File[]) null);
        // 斷言
        assertEquals(mailLogId, resultMailLogId);
        // 斷言呼叫
        verify(mailProducer).sendMailSendMessage(eq(mailLogId),
                argThat(toMailSet -> toMailSet.contains(user.getEmail()) && toMailSet.contains("admin@test.com")),
                argThat(ccMailSet -> ccMailSet.contains("cc@test.com")),
                argThat(bccMailSet -> bccMailSet.contains("bcc@test.com")),
                eq(account.getId()), eq(template.getNickname()), eq("login 驗證碼"), eq(content), isNull());
    }

    /**
     * 傳送成功，當郵件範本開啟時
     */
    @Test
    public void testSendSingleMail_successWhenMailTemplateEnable() {
        // 準備引數
        String mail = randomEmail();
        Long userId = randomLongId();
        Integer userType = randomEle(UserTypeEnum.values()).getValue();
        String templateCode = RandomUtils.randomString();
        Map<String, Object> templateParams = MapUtil.<String, Object>builder().put("code", "1234")
                .put("op", "login").build();
        Collection<String> toMails = Lists.newArrayList(mail);
        // mock MailTemplateService 的方法
        MailTemplateDO template = randomPojo(MailTemplateDO.class, o -> {
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
            o.setTitle("驗證碼通知");
            o.setContent("驗證碼為{code}, 操作為{op}");
            o.setParams(Lists.newArrayList("code", "op"));
        });
        when(mailTemplateService.getMailTemplateByCodeFromCache(eq(templateCode))).thenReturn(template);
        String content = RandomUtils.randomString();
        when(mailTemplateService.formatMailTemplateContent(eq(template.getContent()), eq(templateParams)))
                .thenReturn(content);
        // mock MailAccountService 的方法
        MailAccountDO account = randomPojo(MailAccountDO.class);
        when(mailAccountService.getMailAccountFromCache(eq(template.getAccountId()))).thenReturn(account);
        // mock MailLogService 的方法
        Long mailLogId = randomLongId();
        when(mailLogService.createMailLog(eq(userId), eq(userType),
                argThat(toMailSet -> toMailSet.contains(mail)),
                argThat(Collection::isEmpty),
                argThat(Collection::isEmpty),
                eq(account), eq(template), eq(content), eq(templateParams), eq(true))).thenReturn(mailLogId);

        // 呼叫
        Long resultMailLogId = mailSendService.sendSingleMail(toMails, null, null, userId, userType, templateCode, templateParams, (java.io.File[]) null);
        // 斷言
        assertEquals(mailLogId, resultMailLogId);
        // 斷言呼叫
        verify(mailProducer).sendMailSendMessage(eq(mailLogId),
                argThat(toMailSet -> toMailSet.contains(mail)),
                argThat(Collection::isEmpty),
                argThat(Collection::isEmpty),
                eq(account.getId()), eq(template.getNickname()), eq("驗證碼通知"), eq(content), isNull());
    }

    /**
     * 傳送成功，標題按純文字處理：替換引數、按原有替換鏈反轉義 HTML 實體，不按 HTML 正文解析
     */
    @Test
    public void testSendSingleMail_plainTextTitle() {
        // 準備引數
        String templateCode = RandomUtils.randomString();
        Map<String, Object> templateParams = MapUtil.<String, Object>builder().put("shop", "芋道 <商城>").build();
        Collection<String> toMails = Lists.newArrayList("admin@test.com");
        // mock MailTemplateService 的方法
        MailTemplateDO template = randomPojo(MailTemplateDO.class, o -> {
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
            o.setTitle("【{shop}】研發 & 運維 &amp; 測試 <待發貨>&nbsp;&amp;lt;急&amp;gt; &amp;amp;");
            o.setContent("<p>{shop}</p>");
            o.setParams(Lists.newArrayList("shop"));
        });
        when(mailTemplateService.getMailTemplateByCodeFromCache(eq(templateCode))).thenReturn(template);
        String content = RandomUtils.randomString();
        when(mailTemplateService.formatMailTemplateContent(eq(template.getContent()), eq(templateParams)))
                .thenReturn(content);
        // mock MailAccountService 的方法
        MailAccountDO account = randomPojo(MailAccountDO.class);
        when(mailAccountService.getMailAccountFromCache(eq(template.getAccountId()))).thenReturn(account);
        // mock MailLogService 的方法
        Long mailLogId = randomLongId();
        when(mailLogService.createMailLog(isNull(), isNull(), any(), any(), any(),
                eq(account), eq(template), eq(content), eq(templateParams), eq(true))).thenReturn(mailLogId);

        // 呼叫
        mailSendService.sendSingleMail(toMails, null, null, null, null, templateCode, templateParams, (File[]) null);
        // 斷言：MQ 訊息中的標題完整保留 &、尖括號，引數被替換；
        // 實體按原有替換鏈反轉義：&amp;lt; 還原為 <，&nbsp; 為 ASCII 空格，&amp;amp; 只還原一次為 &amp;
        String expectedTitle = "【芋道 <商城>】研發 & 運維 & 測試 <待發貨> <急> &amp;";
        ArgumentCaptor<String> titleCaptor = ArgumentCaptor.forClass(String.class);
        verify(mailProducer).sendMailSendMessage(eq(mailLogId), any(), any(), any(),
                eq(account.getId()), eq(template.getNickname()), titleCaptor.capture(), eq(content), isNull());
        assertEquals(expectedTitle, titleCaptor.getValue());
        // 斷言：標題沒有走 HTML 正文格式化
        verify(mailTemplateService, never()).formatMailTemplateContent(eq(template.getTitle()), any());

        // 繼續執行 MQ 消費，斷言最終傳給 MailUtil.send 的標題一致
        try (MockedStatic<MailUtil> mailUtilMock = mockStatic(MailUtil.class)) {
            MailSendMessage message = randomPojo(MailSendMessage.class, o -> o.setLogId(mailLogId)
                    .setAccountId(template.getAccountId()).setNickname(template.getNickname())
                    .setTitle(titleCaptor.getValue()).setContent(content));
            String messageId = randomString();
            mailUtilMock.when(() -> MailUtil.send(any(MailAccount.class), eq(message.getToMails()),
                    eq(message.getCcMails()), eq(message.getBccMails()), eq(expectedTitle), eq(content),
                    eq(true), eq(message.getAttachments()))).thenReturn(messageId);

            // 呼叫
            mailSendService.doSendMail(message);
            // 斷言
            verify(mailLogService).updateMailSendResult(eq(mailLogId), eq(messageId), isNull());
        }
    }

    /**
     * 傳送成功，當郵件範本關閉時
     */
    @Test
    public void testSendSingleMail_successWhenMailTemplateDisable() {
        // 準備引數
        String mail = randomEmail();
        Long userId = randomLongId();
        Integer userType = randomEle(UserTypeEnum.values()).getValue();
        String templateCode = RandomUtils.randomString();
        Map<String, Object> templateParams = MapUtil.<String, Object>builder().put("code", "1234")
                .put("op", "login").build();
        Collection<String> toMails = Lists.newArrayList(mail);
        // mock MailTemplateService 的方法
        MailTemplateDO template = randomPojo(MailTemplateDO.class, o -> {
            o.setStatus(CommonStatusEnum.DISABLE.getStatus());
            o.setContent("驗證碼為{code}, 操作為{op}");
            o.setParams(Lists.newArrayList("code", "op"));
        });
        when(mailTemplateService.getMailTemplateByCodeFromCache(eq(templateCode))).thenReturn(template);
        String content = RandomUtils.randomString();
        when(mailTemplateService.formatMailTemplateContent(eq(template.getContent()), eq(templateParams)))
                .thenReturn(content);
        // mock MailAccountService 的方法
        MailAccountDO account = randomPojo(MailAccountDO.class);
        when(mailAccountService.getMailAccountFromCache(eq(template.getAccountId()))).thenReturn(account);
        // mock MailLogService 的方法
        Long mailLogId = randomLongId();
        when(mailLogService.createMailLog(eq(userId), eq(userType),
                argThat(toMailSet -> toMailSet.contains(mail)),
                argThat(Collection::isEmpty),
                argThat(Collection::isEmpty),
                eq(account), eq(template), eq(content), eq(templateParams), eq(false))).thenReturn(mailLogId);

        // 呼叫
        Long resultMailLogId = mailSendService.sendSingleMail(toMails, null, null, userId, userType, templateCode, templateParams, (java.io.File[]) null);
        // 斷言
        assertEquals(mailLogId, resultMailLogId);
        // 斷言呼叫
        verify(mailProducer, times(0)).sendMailSendMessage(anyLong(), any(), any(), any(),
                anyLong(), anyString(), anyString(), anyString(), any());
    }

    @Test
    public void testValidateMailTemplateValid_notExists() {
        // 準備引數
        String templateCode = RandomUtils.randomString();
        // mock 方法

        // 呼叫，並斷言異常
        assertServiceException(() -> mailSendService.validateMailTemplate(templateCode),
                MAIL_TEMPLATE_NOT_EXISTS);
    }

    @Test
    public void testValidateTemplateParams_paramMiss() {
        // 準備引數
        MailTemplateDO template = randomPojo(MailTemplateDO.class,
                o -> o.setParams(Lists.newArrayList("code")));
        Map<String, Object> templateParams = new HashMap<>();
        // mock 方法

        // 呼叫，並斷言異常
        assertServiceException(() -> mailSendService.validateTemplateParams(template, templateParams),
                MAIL_SEND_TEMPLATE_PARAM_MISS, "code");
    }

    @Test
    public void testSendSingleMail_noValidEmail() {
        // 準備引數
        Long userId = randomLongId();
        String templateCode = RandomUtils.randomString();
        Map<String, Object> templateParams = MapUtil.<String, Object>builder().put("code", "1234")
                .put("op", "login").build();
        Collection<String> toMails = Lists.newArrayList("invalid-email"); // 非法信箱
        // mock MailTemplateService 的方法
        MailTemplateDO template = randomPojo(MailTemplateDO.class, o -> {
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
            o.setContent("驗證碼為{code}, 操作為{op}");
            o.setParams(Lists.newArrayList("code", "op"));
        });
        when(mailTemplateService.getMailTemplateByCodeFromCache(eq(templateCode))).thenReturn(template);

        // mock MailAccountService 的方法
        MailAccountDO account = randomPojo(MailAccountDO.class);
        when(mailAccountService.getMailAccountFromCache(eq(template.getAccountId()))).thenReturn(account);

        // 呼叫，並斷言異常
        assertServiceException(() -> mailSendService.sendSingleMail(toMails, null, null, userId,
                UserTypeEnum.ADMIN.getValue(), templateCode, templateParams, (java.io.File[]) null),
                MAIL_SEND_MAIL_NOT_EXISTS);
    }

    @Test
    public void testDoSendMail_success() {
        try (final MockedStatic<MailUtil> mailUtilMock = mockStatic(MailUtil.class)) {
            // 準備引數
            MailSendMessage message = randomPojo(MailSendMessage.class, o -> o.setNickname("芋艿"));
            // mock 方法（獲得信箱帳號）
            MailAccountDO account = randomPojo(MailAccountDO.class, o -> o.setMail("7685@qq.com").setTimeout(0));
            when(mailAccountService.getMailAccountFromCache(eq(message.getAccountId())))
                    .thenReturn(account);

            // mock 方法（傳送郵件）
            String messageId = randomString();
            mailUtilMock.when(() -> MailUtil.send(
                    argThat(mailAccount -> {
                        assertEquals("芋艿 <7685@qq.com>", mailAccount.getFrom());
                        assertTrue(mailAccount.isAuth());
                        assertEquals(account.getUsername(), mailAccount.getUser());
                        assertArrayEquals(account.getPassword().toCharArray(), mailAccount.getPass());
                        assertEquals(account.getHost(), mailAccount.getHost());
                        assertEquals(account.getPort(), mailAccount.getPort());
                        assertEquals(account.getSslEnable(), mailAccount.isSslEnable());
                        assertNull(mailAccount.getSmtpProps().getProperty("mail.smtp.timeout"));
                        return true;
                    }), eq(message.getToMails()), eq(message.getCcMails()), eq(message.getBccMails()),
                    eq(message.getTitle()), eq(message.getContent()), eq(true), eq(message.getAttachments())))
                    .thenReturn(messageId);

            // 呼叫
            mailSendService.doSendMail(message);
            // 斷言
            verify(mailLogService).updateMailSendResult(eq(message.getLogId()), eq(messageId), isNull());
        }
    }

    @Test
    public void testDoSendMail_exception() {
        try (MockedStatic<MailUtil> mailUtilMock = mockStatic(MailUtil.class)) {
            // 準備引數
            MailSendMessage message = randomPojo(MailSendMessage.class, o -> o.setNickname("芋艿"));
            // mock 方法（獲得信箱帳號）
            MailAccountDO account = randomPojo(MailAccountDO.class, o -> o.setMail("7685@qq.com").setTimeout(10000));
            when(mailAccountService.getMailAccountFromCache(eq(message.getAccountId())))
                    .thenReturn(account);

            // mock 方法（傳送郵件）
            Exception e = new NullPointerException("啦啦啦");
            mailUtilMock.when(() -> MailUtil.send(argThat(mailAccount -> {
                        assertEquals("芋艿 <7685@qq.com>", mailAccount.getFrom());
                        assertTrue(mailAccount.isAuth());
                        assertEquals(account.getUsername(), mailAccount.getUser());
                        assertArrayEquals(account.getPassword().toCharArray(), mailAccount.getPass());
                        assertEquals(account.getHost(), mailAccount.getHost());
                        assertEquals(account.getPort(), mailAccount.getPort());
                        assertEquals(account.getSslEnable(), mailAccount.isSslEnable());
                        // 讀取超時為 0 時不限制，不寫入 SMTP 屬性
                        assertEquals("10000", mailAccount.getSmtpProps().getProperty("mail.smtp.timeout"));
                        return true;
                    }), eq(message.getToMails()), eq(message.getCcMails()), eq(message.getBccMails()),
                    eq(message.getTitle()), eq(message.getContent()), eq(true), same(message.getAttachments()))).thenThrow(e);

            // 呼叫
            mailSendService.doSendMail(message);
            // 斷言
            verify(mailLogService).updateMailSendResult(eq(message.getLogId()), isNull(), same(e));
        }
    }

    @Test
    public void testDoSendMail_readTimeout() throws Exception {
        // 準備引數：本地 SMTP 服務端只接受連線、不傳送問候語，讀取超時 500 毫秒
        ExecutorService executor = Executors.newFixedThreadPool(2, DAEMON_THREAD_FACTORY);
        ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
        Future<Socket> accepted = executor.submit(server::accept);
        try {
            MailSendMessage message = mockLocalMailAccount(server.getLocalPort(), 500);

            // 呼叫：經真實 MailUtil 連線本地服務端
            long start = System.nanoTime();
            executor.submit(() -> mailSendService.doSendMail(message)).get(5, TimeUnit.SECONDS);
            long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            // 斷言：等待問候語讀取超時，失敗結果寫入傳送日誌
            ArgumentCaptor<Exception> exceptionCaptor = ArgumentCaptor.forClass(Exception.class);
            verify(mailLogService).updateMailSendResult(eq(message.getLogId()), isNull(), exceptionCaptor.capture());
            assertTrue(ExceptionUtil.isCausedBy(exceptionCaptor.getValue(), SocketTimeoutException.class));
            assertTrue(elapsedMillis >= 400 && elapsedMillis < 5000, "實際耗時：" + elapsedMillis + " 毫秒");
        } finally {
            closeLocalSmtpServer(server, accepted);
            executor.shutdownNow();
        }
    }

    @Test
    public void testDoSendMail_noReadTimeout() throws Exception {
        // 準備引數：本地 SMTP 服務端只接受連線、不傳送問候語，讀取超時 0 表示不限制
        ExecutorService executor = Executors.newFixedThreadPool(2, DAEMON_THREAD_FACTORY);
        ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
        Future<Socket> accepted = executor.submit(server::accept);
        try {
            MailSendMessage message = mockLocalMailAccount(server.getLocalPort(), 0);

            // 呼叫：經真實 MailUtil 連線本地服務端
            Future<?> sending = executor.submit(() -> mailSendService.doSendMail(message));
            // 斷言：超過正值用例的讀取超時後，仍在等待問候語
            Thread.sleep(1500);
            assertFalse(sending.isDone());
            verifyNoInteractions(mailLogService);

            // 呼叫：服務端主動斷開連線，結束等待
            accepted.get(1, TimeUnit.SECONDS).close();
            sending.get(5, TimeUnit.SECONDS);
            // 斷言：因連線斷開而失敗，不是讀取超時
            ArgumentCaptor<Exception> exceptionCaptor = ArgumentCaptor.forClass(Exception.class);
            verify(mailLogService).updateMailSendResult(eq(message.getLogId()), isNull(), exceptionCaptor.capture());
            assertFalse(ExceptionUtil.isCausedBy(exceptionCaptor.getValue(), SocketTimeoutException.class));
        } finally {
            closeLocalSmtpServer(server, accepted);
            executor.shutdownNow();
        }
    }

    /**
     * 守護執行緒工廠，避免傳送執行緒意外阻塞時拖住測試程序退出
     */
    private static final ThreadFactory DAEMON_THREAD_FACTORY = runnable -> {
        Thread thread = new Thread(runnable);
        thread.setDaemon(true);
        return thread;
    };

    /**
     * mock 指向本機埠的信箱帳號：不啟用 SSL/STARTTLS，使用指定的超時時間，用於連線測試內啟動的本地 SMTP 監聽
     *
     * @param port 本地監聽埠
     * @param timeout 郵件傳送超時時間（毫秒），0 表示不設定超時
     * @return 關聯該帳號的郵件傳送訊息
     */
    private MailSendMessage mockLocalMailAccount(int port, int timeout) {
        MailSendMessage message = randomPojo(MailSendMessage.class, o -> o.setNickname("芋艿")
                .setToMails(Lists.newArrayList("to@example.com")).setCcMails(Collections.emptyList())
                .setBccMails(Collections.emptyList()).setAttachments(new File[0]));
        MailAccountDO account = randomPojo(MailAccountDO.class, o -> o.setMail("from@example.com")
                .setHost("127.0.0.1").setPort(port).setSslEnable(false).setStarttlsEnable(false)
                .setTimeout(timeout));
        when(mailAccountService.getMailAccountFromCache(eq(message.getAccountId()))).thenReturn(account);
        return message;
    }

    private static void closeLocalSmtpServer(ServerSocket server, Future<Socket> accepted) throws Exception {
        // 先關閉已接受的連線，解除仍在等待的傳送執行緒，再關閉監聽埠
        if (accepted.isDone() && !accepted.isCancelled()) {
            try {
                accepted.get().close();
            } catch (ExecutionException ignored) {
                // 監聽埠已關閉，沒有接受到連線
            }
        }
        server.close();
    }

}
