package cn.iocoder.yudao.module.system.service.mail;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.system.controller.admin.mail.vo.template.MailTemplateSaveReqVO;
import cn.iocoder.yudao.module.system.controller.admin.mail.vo.template.MailTemplatePageReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.mail.MailTemplateDO;
import cn.iocoder.yudao.module.system.dal.mysql.mail.MailTemplateMapper;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;

import jakarta.annotation.Resource;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertMap;
import static cn.iocoder.yudao.framework.common.util.date.LocalDateTimeUtils.buildBetweenTime;
import static cn.iocoder.yudao.framework.common.util.date.LocalDateTimeUtils.buildTime;
import static cn.iocoder.yudao.framework.common.util.object.ObjectUtils.cloneIgnoreId;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomCommonStatus;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomLongId;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomPojo;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomString;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.MAIL_TEMPLATE_CODE_EXISTS;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.MAIL_TEMPLATE_NOT_EXISTS;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link MailTemplateServiceImpl} 的單元測試類
 *
 * @author 芋道原始碼
 */
@Import(MailTemplateServiceImpl.class)
public class MailTemplateServiceImplTest extends BaseDbUnitTest {

    @Resource
    private MailTemplateServiceImpl mailTemplateService;

    @Resource
    private MailTemplateMapper mailTemplateMapper;

    @Test
    public void testCreateMailTemplate_success() {
        // 準備引數
        MailTemplateSaveReqVO reqVO = randomPojo(MailTemplateSaveReqVO.class, o -> o.setStatus(randomCommonStatus()))
                .setId(null); // 防止 id 被賦值

        // 呼叫
        Long mailTemplateId = mailTemplateService.createMailTemplate(reqVO);
        // 斷言
        assertNotNull(mailTemplateId);
        // 驗證記錄的屬性是否正確
        MailTemplateDO mailTemplate = mailTemplateMapper.selectById(mailTemplateId);
        assertPojoEquals(reqVO, mailTemplate, "id");
    }

    @Test
    public void testUpdateMailTemplate_success() {
        // 準備引數
        Long id = randomLongId();
        MailTemplateSaveReqVO reqVO = randomPojo(MailTemplateSaveReqVO.class, o -> {
            o.setId(id); // 設定更新的 ID
            o.setStatus(randomCommonStatus());
        });
        // mock 資料：先插入出一條存在的資料
        mailTemplateMapper.insert(randomPojo(MailTemplateDO.class, o -> o.setId(id)));

        // 呼叫
        mailTemplateService.updateMailTemplate(reqVO);
        // 斷言：驗證是否更新正確
        MailTemplateDO mailTemplate = mailTemplateMapper.selectById(id); // 取得最新的
        assertPojoEquals(reqVO, mailTemplate);
    }

    @Test
    public void testCreateMailTemplate_codeExists() {
        // mock 資料
        MailTemplateDO dbMailTemplate = randomPojo(MailTemplateDO.class);
        mailTemplateMapper.insert(dbMailTemplate);
        // 準備引數
        MailTemplateSaveReqVO reqVO = randomPojo(MailTemplateSaveReqVO.class)
                .setId(null).setCode(dbMailTemplate.getCode());

        // 呼叫, 並斷言異常
        assertServiceException(() -> mailTemplateService.createMailTemplate(reqVO),
                MAIL_TEMPLATE_CODE_EXISTS, dbMailTemplate.getCode());
    }

    @Test
    public void testUpdateMailTemplate_codeExists() {
        // mock 資料
        MailTemplateDO dbMailTemplate = randomPojo(MailTemplateDO.class).setCode("existing");
        mailTemplateMapper.insert(dbMailTemplate);
        MailTemplateDO otherMailTemplate = randomPojo(MailTemplateDO.class).setCode("other");
        mailTemplateMapper.insert(otherMailTemplate);
        // 準備引數
        MailTemplateSaveReqVO reqVO = randomPojo(MailTemplateSaveReqVO.class)
                .setId(dbMailTemplate.getId()).setCode(otherMailTemplate.getCode());

        // 呼叫, 並斷言異常
        assertServiceException(() -> mailTemplateService.updateMailTemplate(reqVO),
                MAIL_TEMPLATE_CODE_EXISTS, otherMailTemplate.getCode());
    }

    @Test
    public void testUpdateMailTemplate_sameCode() {
        // 準備引數
        Long id = randomLongId();
        String code = randomString();
        MailTemplateSaveReqVO reqVO = randomPojo(MailTemplateSaveReqVO.class, o -> o.setStatus(randomCommonStatus()))
                .setId(id).setCode(code);
        // mock 資料：已有記錄與引數的編號、編碼都相同
        mailTemplateMapper.insert(randomPojo(MailTemplateDO.class, o -> o.setId(id).setCode(code)));

        // 呼叫
        mailTemplateService.updateMailTemplate(reqVO);
        // 斷言
        assertPojoEquals(reqVO, mailTemplateMapper.selectById(reqVO.getId()));
    }

    @Test
    public void testUpdateMailTemplate_notExists() {
        // 準備引數
        MailTemplateSaveReqVO reqVO = randomPojo(MailTemplateSaveReqVO.class);

        // 呼叫, 並斷言異常
        assertServiceException(() -> mailTemplateService.updateMailTemplate(reqVO), MAIL_TEMPLATE_NOT_EXISTS);
    }

    @Test
    public void testDeleteMailTemplate_success() {
        // mock 資料
        MailTemplateDO dbMailTemplate = randomPojo(MailTemplateDO.class);
        mailTemplateMapper.insert(dbMailTemplate);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbMailTemplate.getId();

        // 呼叫
        mailTemplateService.deleteMailTemplate(id);
        // 驗證資料不存在了
        assertNull(mailTemplateMapper.selectById(id));
    }

    @Test
    public void testDeleteMailTemplate_notExists() {
        // 準備引數
        Long id = randomLongId();

        // 呼叫, 並斷言異常
        assertServiceException(() -> mailTemplateService.deleteMailTemplate(id), MAIL_TEMPLATE_NOT_EXISTS);
    }

    @Test
    public void testGetMailTemplatePage() {
        // 準備引數
        MailTemplatePageReqVO reqVO = new MailTemplatePageReqVO();
        reqVO.setName("原");
        reqVO.setCode("est_01");
        reqVO.setAccountId(1L);
        reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus());
        reqVO.setCreateTime(buildBetweenTime(2023, 2, 1, 2023, 2, 5));
        // mock 資料
        MailTemplateDO dbMailTemplate = randomPojo(MailTemplateDO.class, o -> { // 等會查詢到
            o.setName("原始碼");
            o.setCode("test_01");
            o.setAccountId(1L);
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
            o.setCreateTime(buildTime(2023, 2, 3));
        });
        mailTemplateMapper.insert(dbMailTemplate);
        // 測試 name 不匹配
        mailTemplateMapper.insert(cloneIgnoreId(dbMailTemplate, o -> o.setName("芋道")));
        // 測試 code 不匹配
        mailTemplateMapper.insert(cloneIgnoreId(dbMailTemplate, o -> o.setCode("test_02")));
        // 測試 accountId 不匹配
        mailTemplateMapper.insert(cloneIgnoreId(dbMailTemplate, o -> o.setAccountId(2L)));
        // 測試 status 不匹配
        mailTemplateMapper.insert(cloneIgnoreId(dbMailTemplate, o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus())));
        // 測試 createTime 不匹配
        mailTemplateMapper.insert(cloneIgnoreId(dbMailTemplate, o -> o.setCreateTime(buildTime(2023, 1, 5))));

        // 呼叫
        PageResult<MailTemplateDO> pageResult = mailTemplateService.getMailTemplatePage(reqVO);
        // 斷言
        assertEquals(1, pageResult.getTotal());
        assertEquals(1, pageResult.getList().size());
        assertPojoEquals(dbMailTemplate, pageResult.getList().get(0));
    }

    @Test
    public void testGetMailTemplateList() {
        // mock 資料
        MailTemplateDO dbMailTemplate01 = randomPojo(MailTemplateDO.class);
        mailTemplateMapper.insert(dbMailTemplate01);
        MailTemplateDO dbMailTemplate02 = randomPojo(MailTemplateDO.class);
        mailTemplateMapper.insert(dbMailTemplate02);

        // 呼叫
        List<MailTemplateDO> list = mailTemplateService.getMailTemplateList();
        // 斷言：列表查詢沒有排序，按編號匹配後比較
        assertEquals(2, list.size());
        Map<Long, MailTemplateDO> mailTemplateMap = convertMap(list, MailTemplateDO::getId);
        assertEquals(dbMailTemplate01, mailTemplateMap.get(dbMailTemplate01.getId()));
        assertEquals(dbMailTemplate02, mailTemplateMap.get(dbMailTemplate02.getId()));
    }

    @Test
    public void testGetMailTemplateListByStatus() {
        // mock 資料
        MailTemplateDO dbMailTemplate = randomPojo(MailTemplateDO.class,
                o -> o.setStatus(CommonStatusEnum.ENABLE.getStatus()));
        mailTemplateMapper.insert(dbMailTemplate);
        mailTemplateMapper.insert(cloneIgnoreId(dbMailTemplate,
                o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus())));

        // 呼叫
        List<MailTemplateDO> list = mailTemplateService.getMailTemplateListByStatus(
                CommonStatusEnum.ENABLE.getStatus());
        // 斷言
        assertEquals(1, list.size());
        assertPojoEquals(dbMailTemplate, list.get(0));
    }

    @Test
    public void testGetMailTemplate() {
        // mock 資料
        MailTemplateDO dbMailTemplate = randomPojo(MailTemplateDO.class);
        mailTemplateMapper.insert(dbMailTemplate);
        // 準備引數
        Long id = dbMailTemplate.getId();

        // 呼叫
        MailTemplateDO mailTemplate = mailTemplateService.getMailTemplate(id);
        // 斷言
        assertPojoEquals(dbMailTemplate, mailTemplate);
    }

    @Test
    public void testGetMailTemplateByCodeFromCache() {
        // mock 資料
        MailTemplateDO dbMailTemplate = randomPojo(MailTemplateDO.class);
        mailTemplateMapper.insert(dbMailTemplate);
        // 準備引數
        String code = dbMailTemplate.getCode();

        // 呼叫
        MailTemplateDO mailTemplate = mailTemplateService.getMailTemplateByCodeFromCache(code);
        // 斷言
        assertPojoEquals(dbMailTemplate, mailTemplate);
    }

    @Test
    public void testFormatMailTemplateContent() {
        // 準備引數
        Map<String, Object> params = new HashMap<>();
        params.put("name", "小紅");
        params.put("what", "飯");

        // 呼叫，並斷言
        assertEquals("小紅，你好，飯吃了嗎？",
                mailTemplateService.formatMailTemplateContent("{name}，你好，{what}吃了嗎？", params));
    }

    @Test
    public void testFormatMailTemplateContent_htmlEntitiesAsText() {
        // 準備引數
        Map<String, Object> params = new HashMap<>();
        params.put("title", "測試標題");

        // 測試 HTML 實體按標準 HTML 解析為文字，不再反轉義成標籤
        String content = "<h1>{title}</h1>&lt;p&gt;這是一個測試&lt;/p&gt;&amp;nbsp;空格";
        // 呼叫，並斷言
        Document document = Jsoup.parseBodyFragment(mailTemplateService.formatMailTemplateContent(content, params));
        assertEquals("測試標題", document.select("h1").text());
        assertTrue(document.select("p").isEmpty());
        assertEquals("<p>這是一個測試</p>&nbsp;空格", document.body().textNodes().get(0).getWholeText());
    }

    @Test
    public void testFormatMailTemplateContent_codeBlockFormatting() {
        // 準備引數
        Map<String, Object> params = new HashMap<>();
        params.put("name", "測試");

        // 測試程式碼塊格式化
        String content = "<pre><code>public class Test {\n    public static void main(String[] args) {\n        System.out.println(\"Hello {name}\"));\n    }\n}</code></pre>";

        // 呼叫，並斷言結果
        String result = mailTemplateService.formatMailTemplateContent(content, params);
        // 斷言 pre 標籤被替換為 div 標籤
        assertTrue(result.contains("<div><code>public class Test {"));
        assertTrue(result.contains("System.out.println(\"Hello 測試\""));
        assertTrue(result.contains("</code></div>"));
    }

    @Test
    public void testFormatMailTemplateContent_preToDiv() {
        // 準備引數
        Map<String, Object> params = new HashMap<>();
        params.put("content", "測試內容");

        // 測試 pre 標籤替換為 div 標籤
        String content = "<pre><code>{content}</code></pre>";
        String result = mailTemplateService.formatMailTemplateContent(content, params);
        // 斷言結果中包含 div 標籤，而不包含 pre 標籤
        assertTrue(result.contains("<div><code>測試內容</code></div>"));
    }

    @Test
    public void testFormatMailTemplateContent_completeHtml() {
        // 準備引數
        Map<String, Object> params = new HashMap<>();
        params.put("username", "testuser");
        params.put("company", "測試公司");

        // 測試完整的 HTML 郵件範本
        String content = "<!DOCTYPE html>\n <html lang=\"en\">\n <head>\n  <meta http-equiv=\"Content-Type\" content=\"text/html; charset=UTF-8\">\n  <meta charset=\"UTF-8\">\n  <title>Title</title>\n </head>\n <body>\n <div>\n  <includetail>\n      <div>\n          <div class=\"open_email\" style=\"margin: 8px; \">\n              <div>\n                  <br>\n                  <span class=\"genEmailContent\">\n                      <div id=\"cTMail-Wrap\" style=\"word-break: break-all;box-sizing:border-box;text-align:left;min-width:320px; max-width:660px; border:1px solid #f6f6f6; background-color:#f7f8fa; margin:auto; padding:20px 0 30px; font-family:'helvetica neue',PingFangSC-Light,arial,'hiragino sans gb','microsoft yahei ui','microsoft yahei',simsun,sans-serif\">\n                          <div class=\"main-content\">\n                              <table style=\"width:100%;font-weight:300;margin-bottom:10px;border-collapse:collapse\">\n                                  <tbody>\n                                  <tr style=\"font-weight:300\">\n                                      <td style=\"width:3%;max-width:30px;\"></td>\n                                      <td style=\"max-width:600px;\">\n                                          <div id=\"cTMail-logo\" style=\"width:92px; height:36px;\">\n                                              <a href=\"\">\n                                                  <img border=\"0\" src=\"左上角圖片logo\" style=\"width:120px; height:36px;display:block\">\n                                              </a>\n                                          </div>\n                                          <div style=\"color: #C2C5C9;width: 260px;float: right;font-size: 12px;\">此郵件由系統發出，請勿直接回復或轉發他人</div>\n                                          <p style=\"height:2px;background-color: #00a4ff;border: 0;font-size:0;padding:0;width:100%;margin-top:20px;\"></p>\n                                          <div id=\"cTMail-inner\" style=\"background-color:#fff; padding:23px 0 20px;box-shadow: 0px 1px 1px 0px rgba(122, 55, 55, 0.2);text-align:left;\">\n                                              <table style=\"width:100%;font-weight:300;margin-bottom:10px;border-collapse:collapse;\">\n                                                  <tbody>\n                                                  <tr style=\"font-weight:300\">\n                                                      <td style=\"width:3.2%;max-width:30px;\"></td>\n                                                      <td style=\"max-width:480px;\">\n                                                          <h1 id=\"cTMail-title\" style=\"font-size: 20px; line-height: 36px; margin: 0px 0px 22px;\">\n                                                              尊敬的 {username}，\n                                                          </h1>\n                                                          <dl style=\"font-size: 14px; color: #595E65; line-height: 18px;\">\n                                                              <dd style=\"margin: 0px 0px 6px; padding: 0px; font-size: 14px; line-height: 22px;\">\n                                                                  <p id=\"cTMail-sender\" style=\"font-size: 14px; line-height: 26px; word-wrap: break-word; word-break: break-all; margin-top: 32px;\">\n                                                                     內容<br>\n 內容<br>\n 內容123<br><br>\n\n 如果您在使用過程中遇到任何問題或者有任何建議，都可以隨時聯絡我們的客戶團隊，我們將竭誠為您服務。\n\n\n\n\n <br>\n                                                                      <br>\n                                                                      {company}<br>\n                                                                      地址：xxxxx<br>\n                                                                      信箱：lambc77@163.com\n                                                                  </p>\n                                                              </dd>\n                                                          </dl>\n                                                          <hr style=\"border: 0.1px solid #e5e5e5;\"/>\n                                                           <dl style=\"font-size: 14px; color: #595E65; line-height: 18px;\">\n                                                               <div style=\"color: #93979B;\">\n                                                                   <strong>宣告：本郵件含有保密資訊，僅限於收件人所用。禁止任何人未經發件人許可，以任何形式（包括但不限於部分的洩露、複製或散發）不當的使用本郵件中的資訊。如果您錯收了本郵件，請您立即電話或郵件通知發件人並刪除本郵件，謝謝！\n </strong><br>\n                                                               </div>\n                                                           </dl>\n                                                      </td>\n                                                      <td style=\"width:3.2%;max-width:30px;\"></td>\n                                                  </tr>\n                                                  </tbody>\n                                              </table>\n                                          </div>\n                                      </td>\n                                      <td style=\"width:3%;max-width:30px;\"></td>\n                                  </tr>\n                                  </tbody>\n                              </table>\n                          </div>\n                      </div>\n                  </span>\n              </div>\n          </div>\n      </div>\n  </includetail>\n </div>\n </body>\n <script>\n\n </script>\n </html>";

        // 呼叫，並斷言成功處理
        String result = mailTemplateService.formatMailTemplateContent(content, params);
        // 斷言結果中包含替換後的變數
        assertTrue(result.contains("尊敬的 testuser"));
        assertTrue(result.contains("測試公司"));
        // 斷言結果是完整的 HTML 文件，head 內容被保留
        assertTrue(StrUtil.startWithIgnoreCase(result, "<!doctype html>"));
        Document document = Jsoup.parse(result);
        assertEquals("en", document.selectFirst("html").attr("lang"));
        assertEquals("Title", document.title());
        assertEquals(2, document.select("head > meta").size());
    }

    @Test
    public void testFormatMailTemplateContent_fullDocumentKeepsHeadAndStyle() {
        // 準備引數
        Map<String, Object> params = new HashMap<>();
        params.put("title", "通知");

        // 測試完整文件中的 head、style 被保留，body 中的程式碼塊被格式化
        String content = "<!DOCTYPE html><html lang=\"zh\"><head><meta charset=\"UTF-8\"><title>{title}</title>"
                + "<style>.code > span { color: #f00; }</style></head>"
                + "<body><p>你好</p><pre class=\"p\"><code class=\"c\">x</code></pre></body></html>";
        String result = mailTemplateService.formatMailTemplateContent(content, params);

        // 斷言
        assertTrue(StrUtil.startWithIgnoreCase(result, "<!doctype html>"));
        assertTrue(result.contains("<style>.code > span { color: #f00; }</style>"));
        assertTrue(result.contains("<body><p>你好</p><div><code>x</code></div></body>"));
        Document document = Jsoup.parse(result);
        assertEquals("zh", document.selectFirst("html").attr("lang"));
        assertEquals("通知", document.title());
        assertEquals("UTF-8", document.selectFirst("head > meta").attr("charset"));
    }

    @Test
    public void testFormatMailTemplateContent_emptyContent() {
        // 準備引數
        Map<String, Object> params = new HashMap<>();

        // 測試空內容
        assertEquals("", mailTemplateService.formatMailTemplateContent("", params));
        assertNull(mailTemplateService.formatMailTemplateContent(null, params));
    }

    @Test
    public void testFormatMailTemplateContent_noParams() {
        // 準備引數
        Map<String, Object> params = new HashMap<>();

        // 測試沒有引數需要替換的情況
        String content = "<pre><code>System.out.println(\"Hello World\");</code></pre>";
        String result = mailTemplateService.formatMailTemplateContent(content, params);
        assertTrue(result.contains("<div><code>System.out.println(\"Hello World\");</code></div>"));
    }

    @Test
    public void testFormatMailTemplateContent_multiplePreTags() {
        // 準備引數
        Map<String, Object> params = new HashMap<>();
        params.put("param1", "value1");
        params.put("param2", "value2");

        // 測試多個 pre 標籤的情況
        String content = "<pre><code>First code block: {param1}</code></pre>\n" +
                "<p>Some text between code blocks</p>\n" +
                "<pre><code>Second code block: {param2}</code></pre>";
        String result = mailTemplateService.formatMailTemplateContent(content, params);
        // 斷言兩個pre標籤都被替換為div標籤
        assertTrue(result.contains("<div><code>First code block: value1</code></div>"));
        assertTrue(result.contains("<div><code>Second code block: value2</code></div>"));
    }

    @Test
    public void testFormatMailTemplateContent_specialCharacters() {
        // 準備引數
        Map<String, Object> params = new HashMap<>();

        // 簡化測試，只測試基本的 HTML 特殊字元
        String content = "&lt;div&gt;測試 &amp; 特殊字元&lt;/div&gt;";
        String result = mailTemplateService.formatMailTemplateContent(content, params);
        // 斷言特殊字元按標準 HTML 顯示為文字
        Document document = Jsoup.parseBodyFragment(result);
        assertTrue(document.body().children().isEmpty());
        assertEquals("<div>測試 & 特殊字元</div>", document.body().text());
    }

    @Test
    public void testCountByAccountId() {
        // mock 資料
        MailTemplateDO dbMailTemplate = randomPojo(MailTemplateDO.class);
        mailTemplateMapper.insert(dbMailTemplate);
        // 測試 accountId 不匹配
        mailTemplateMapper.insert(cloneIgnoreId(dbMailTemplate, o -> o.setAccountId(2L)));
        // 準備引數
        Long accountId = dbMailTemplate.getAccountId();

        // 呼叫
        long count = mailTemplateService.getMailTemplateCountByAccountId(accountId);
        // 斷言
        assertEquals(1, count);
    }

    @Test
    public void testDifferenceWithHtmlContent() {
        // 準備包含 HTML 格式的範本內容
        String content = "<div style='font-family: Arial, sans-serif; color: #333;'>" +
                "<h1>Welcome, {username}!</h1>" +
                "<p>Your account has been created successfully.</p>" +
                "<div style='background-color: #f0f0f0; padding: 10px; border-radius: 5px;'>" +
                "<strong>Account Details:</strong><br>" +
                "Username: {username}<br>" +
                "Email: {email}<br>" +
                "Role: {role}<br>" +
                "</div>" +
                "<p>Please click <a href='{activationLink}'>here</a> to activate your account.</p>" +
                "<pre><code>public class WelcomeMessage {\n    public static void main(String[] args) {\n        System.out.println(\"Hello {username}!\");\n    }\n}</code></pre>" +
                "</div>";

        Map<String, Object> params = new HashMap<>();
        params.put("username", "testuser");
        params.put("email", "test@163.com");
        params.put("role", "admin");
        params.put("activationLink", "https://example.com/activate?code=12345");

        // 1. 使用 parseTemplateContentParams：只提取引數名稱，忽略了 HTML 格式
        List<String> parsedParams = mailTemplateService.parseTemplateContentParams(content);
        System.out.println("parseTemplateContentParams結果：" + parsedParams);

        // 斷言：只提取了純引數名稱，沒有 HTML 格式
        assertEquals(6, parsedParams.size());
        // 檢查所有引數型別
        assertEquals(3, parsedParams.stream().filter("username"::equals).count());
        assertEquals(1, parsedParams.stream().filter("email"::equals).count());
        assertEquals(1, parsedParams.stream().filter("role"::equals).count());
        assertEquals(1, parsedParams.stream().filter("activationLink"::equals).count());
        // 斷言：沒有包含任何 HTML 標籤
        for (String param : parsedParams) {
            assertFalse(param.contains("<"));
            assertFalse(param.contains(">"));
        }

        // 2. 使用 formatMailTemplateContent：處理 HTML 格式，生成最終內容
        String formattedContent = mailTemplateService.formatMailTemplateContent(content, params);
        System.out.println("formatMailTemplateContent結果：" + formattedContent);

        // 斷言：HTML 格式被保留並處理
        Document document = Jsoup.parseBodyFragment(formattedContent);
        assertEquals("font-family: Arial, sans-serif; color: #333;", document.body().child(0).attr("style"));
        assertTrue(formattedContent.contains("<h1>Welcome, testuser!</h1>"));
        assertEquals("https://example.com/activate?code=12345", document.selectFirst("a").attr("href"));
        assertEquals("here", document.selectFirst("a").text());
        assertTrue(formattedContent.contains("<div><code>public class WelcomeMessage {"));
        assertTrue(formattedContent.contains("</code></div>"));
        // 斷言：所有引數都被正確替換
        assertFalse(formattedContent.contains("{username}"));
        assertFalse(formattedContent.contains("{email}"));
        assertFalse(formattedContent.contains("{role}"));
        assertFalse(formattedContent.contains("{activationLink}"));
    }

    @Test
    public void testFormatMailTemplateContent_dollarInCodeBlock() {
        // 準備引數
        Map<String, Object> params = new HashMap<>();

        // 測試程式碼塊中包含 $ 與 \\（歷史上 appendReplacement 會拋 IllegalArgumentException: Illegal group reference）
        String content = "<pre><code>echo $HOME && ls \\root</code></pre>";

        // 呼叫，並斷言內容原樣保留
        String result = mailTemplateService.formatMailTemplateContent(content, params);
        assertTrue(result.contains("<div><code>"));
        assertEquals("echo $HOME && ls \\root", Jsoup.parseBodyFragment(result).selectFirst("div > code").wholeText());
    }

    @Test
    public void testFormatMailTemplateContent_codeWhitespace() {
        // 準備引數
        Map<String, Object> params = new HashMap<>();

        // 測試程式碼塊中的換行、縮排被保留
        String content = "<pre><code class=\"language-java\">if (a) {\n    return \"$1\\n\";\n}\n</code></pre>";

        // 呼叫，並斷言
        assertEquals("<div><code>if (a) {\n    return \"$1\\n\";\n}\n</code></div>",
                mailTemplateService.formatMailTemplateContent(content, params));
    }

    @Test
    public void testFormatMailTemplateContent_unclosedPreTags() {
        // 準備引數：大量未閉合的標籤（歷史上多次正則掃描會對每個 <pre> 反覆掃描到末尾，耗時平方級增長）
        Map<String, Object> params = new HashMap<>();
        String content01 = StrUtil.repeat("<pre>", 20000) + "末尾 &amp; 內容";
        String content02 = StrUtil.repeat("<pre><code class=\"a\">", 20000) + "末尾";
        String content03 = StrUtil.repeat("&lt;pre title=&quot;", 20000);

        // 呼叫，並斷言可終止，未閉合的標籤按標準 HTML 自動修復，可見文字保留
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            String result01 = mailTemplateService.formatMailTemplateContent(content01, params);
            assertFalse(result01.contains("<pre"));
            assertEquals("末尾 & 內容", Jsoup.parseBodyFragment(result01).text());
            String result02 = mailTemplateService.formatMailTemplateContent(content02, params);
            assertFalse(result02.contains("<pre"));
            assertEquals("末尾", Jsoup.parseBodyFragment(result02).text());
            String result03 = mailTemplateService.formatMailTemplateContent(content03, params);
            assertEquals(StrUtil.repeat("<pre title=\"", 20000), Jsoup.parseBodyFragment(result03).text());
        });
    }

    @Test
    public void testFormatMailTemplateContent_angleBracketInAttributes() {
        // 準備引數：pre、code 的單雙引號屬性中包含 &lt; &gt;
        Map<String, Object> params = new HashMap<>();
        String content = "<pre class=\"a &lt; b\" title='c &gt; d'><code class=\"x &gt; y\" data-a='&lt;z&gt;'>int a = 1;</code></pre>"
                + "<p>after</p>";

        // 呼叫，並斷言屬性被去掉，正文完整
        assertEquals("<div><code>int a = 1;</code></div><p>after</p>",
                mailTemplateService.formatMailTemplateContent(content, params));
    }

    @Test
    public void testFormatMailTemplateContent_closePreInCodeAndSpanAttributes() {
        // 準備引數：code 屬性、程式碼內部 span 高亮標籤屬性中包含 &lt;/pre&gt;
        Map<String, Object> params = new HashMap<>();
        String content = "<pre><code class=\"language-html\" data-end=\"&lt;/pre&gt;\">"
                + "<span class=\"hljs-tag\" title=\"&lt;/pre&gt;\">&lt;/pre&gt;</span></code></pre>"
                + "<pre><code>second</code></pre>";

        // 呼叫，並斷言 code 屬性被去掉，span 及其中的文字保留
        String result = mailTemplateService.formatMailTemplateContent(content, params);
        assertFalse(result.contains("<pre"));
        Document document = Jsoup.parseBodyFragment(result);
        assertEquals(2, document.select("div > code").size());
        Element code = document.select("div > code").get(0);
        assertEquals(0, code.attributesSize());
        assertEquals("</pre>", code.selectFirst("span.hljs-tag").attr("title"));
        assertEquals("</pre>", code.selectFirst("span.hljs-tag").text());
        assertEquals("second", document.select("div > code").get(1).text());
    }

    @Test
    public void testFormatMailTemplateContent_sameQuoteEntityInQuotedAttributes() {
        // 準備引數：字面引號包住的屬性中包含同類的 &quot; 或 &#39;
        Map<String, Object> params = new HashMap<>();
        String content = "<pre title=\"say &quot;&gt;&quot;\"><code class='it&#39;s &gt; ok'>first</code></pre>"
                + "<pre><code>second</code></pre>";

        // 呼叫，並斷言後續程式碼塊仍正常格式化
        assertEquals("<div><code>first</code></div><div><code>second</code></div>",
                mailTemplateService.formatMailTemplateContent(content, params));
    }

    @Test
    public void testFormatMailTemplateContent_unquotedAttributeStartsWithQuoteEntity() {
        // 準備引數：字面標籤中，無引號屬性值從 &quot; 或 &#39; 開始
        Map<String, Object> params = new HashMap<>();
        String content = "<pre title=&quot;a><code class=&#39;b>first</code></pre><pre><code>second</code></pre>";

        // 呼叫，並斷言不會誤吞後續程式碼塊
        assertEquals("<div><code>first</code></div><div><code>second</code></div>",
                mailTemplateService.formatMailTemplateContent(content, params));
    }

    @Test
    public void testFormatMailTemplateContent_escapedMarkupAsText() {
        // 準備引數：被 HTML 實體轉義（一次、兩次）的 pre、code 標籤，以及與字面標籤混合的情況
        Map<String, Object> params = new HashMap<>();
        String escaped = "&lt;pre class=&quot;a &gt; b&quot;&gt;&lt;code&gt;x &amp;lt; y&lt;/code&gt;&lt;/pre&gt;";
        String doubleEscaped = "&amp;lt;pre&amp;gt;second&amp;lt;/pre&amp;gt;";
        String mixed01 = "<pre>&lt;code class=&quot;java&quot;&gt;x&lt;/code&gt;</pre>";
        String mixed02 = "&lt;pre&gt;<code class=\"java\">x</code>&lt;/pre&gt;";

        // 呼叫，並斷言轉義的標籤按標準 HTML 顯示為文字，不會變成標籤
        Document document = Jsoup.parseBodyFragment(mailTemplateService.formatMailTemplateContent(escaped, params));
        assertTrue(document.body().children().isEmpty());
        assertEquals("<pre class=\"a > b\"><code>x &lt; y</code></pre>", document.body().text());
        document = Jsoup.parseBodyFragment(mailTemplateService.formatMailTemplateContent(doubleEscaped, params));
        assertTrue(document.body().children().isEmpty());
        assertEquals("&lt;pre&gt;second&lt;/pre&gt;", document.body().text());
        // 斷言字面的 pre 仍替換為 div，字面的 code 按實際結構處理
        document = Jsoup.parseBodyFragment(mailTemplateService.formatMailTemplateContent(mixed01, params));
        assertEquals("<code class=\"java\">x</code>", document.selectFirst("body > div").wholeText());
        assertTrue(document.select("code").isEmpty());
        document = Jsoup.parseBodyFragment(mailTemplateService.formatMailTemplateContent(mixed02, params));
        assertEquals("<pre>x</pre>", document.body().text());
        assertEquals("java", document.selectFirst("body > code").attr("class"));
    }

    @Test
    public void testFormatMailTemplateContent_incompleteHtmlInCodeText() {
        // 準備引數：字面 code 正文中包含轉義的不完整 HTML 示例，後面緊跟下一個程式碼塊
        Map<String, Object> params = new HashMap<>();
        String content = "<pre><code>&lt;img title=&quot;未閉合 alt=&#39;</code></pre><pre><code>second</code></pre>";

        // 呼叫，並斷言兩段程式碼正文均保留為文字，不會吞掉本塊或下一塊
        String result = mailTemplateService.formatMailTemplateContent(content, params);
        Document document = Jsoup.parseBodyFragment(result);
        assertTrue(document.select("img").isEmpty());
        assertEquals(2, document.select("div > code").size());
        assertEquals("<img title=\"未閉合 alt='", document.select("div > code").get(0).wholeText());
        assertEquals("second", document.select("div > code").get(1).wholeText());
    }

    @Test
    public void testFormatMailTemplateContent_preWithoutAdjacentCode() {
        // 準備引數：沒有 code 的 pre，以及 code 未緊貼 pre 的情況
        Map<String, Object> params = new HashMap<>();
        String content = "<pre class=\"x\">plain &amp; text</pre><pre> <code class=\"y\">z</code></pre>";

        // 呼叫，並斷言 pre 替換為 div，內容保留
        assertEquals("<div>plain &amp; text</div><div> <code class=\"y\">z</code></div>",
                mailTemplateService.formatMailTemplateContent(content, params));
    }

}
