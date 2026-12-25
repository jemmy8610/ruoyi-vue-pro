package cn.iocoder.yudao.module.report.service.ajreport.print;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.util.MyBatisUtils;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.tenant.config.TenantProperties;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.db.TenantDatabaseInterceptor;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.AjDataSetCodeRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintCopyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintDataReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintSaveReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportPageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportRespVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.report.AjReportMapper;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.core.security.AjShareSecurityUtils;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetService;
import cn.iocoder.yudao.module.report.service.ajreport.report.AjReportServiceImpl;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareService;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import cn.iocoder.yudao.module.system.api.permission.RoleApi;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.context.NestedTestConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * {@link AjPrintServiceImpl} 的單元測試；跨租戶的用例見 {@link TenantTest}
 *
 * 列印範本是 report_aj_report 裡型別為 print 的一行，刪除、複製等經真實的 {@link AjReportServiceImpl}；分享 Service 是 Mock，
 * 用來驗證刪除範本時撤銷分享
 *
 * @author 芋道原始碼
 */
@Import({AjPrintServiceImpl.class, AjReportServiceImpl.class})
public class AjPrintServiceImplTest extends BaseDbUnitTest {

    private static final Long TENANT_ID = 2L;
    private static final Long OTHER_TENANT_ID = 3L;
    private static final List<String> ALL_TYPES = Arrays.asList("screen", "excel", "word", "pdf", "print");

    static final String CONTENT = "{\"paper\":{\"width\":210,\"height\":297},"
            + "\"template\":{\"panels\":[{\"printElements\":[{\"printElementType\":{\"type\":\"text\"},"
            + "\"options\":{\"field\":\"order.orderNo\"}}]}]}}";

    @Resource
    private AjPrintServiceImpl printService;
    @Resource
    private AjReportMapper reportMapper;

    @MockitoBean
    private AjDataSetService dataSetService;
    @MockitoBean // 刪除報表時撤銷分享
    private AjShareService shareService;
    @MockitoBean
    private SecurityFrameworkService securityFrameworkService;
    @MockitoBean
    private AdminUserApi adminUserApi;
    @MockitoBean
    private RoleApi roleApi;
    @MockitoBean
    private PermissionApi permissionApi;

    static AjPrintSaveReqVO saveReq(String code, String content) {
        AjPrintSaveReqVO reqVO = new AjPrintSaveReqVO();
        reqVO.setCode(code);
        reqVO.setName("發貨單");
        reqVO.setContent(content);
        return reqVO;
    }

    /**
     * 模擬按編碼獲得資料集（最少披露），帶宣告的查詢引數
     */
    private void mockDataSetByCode(String setCode, String... paramNames) {
        AjDataSetCodeRespVO dataSet = new AjDataSetCodeRespVO().setCode(setCode).setName("訂單")
                .setDataSetParams(new ArrayList<>());
        for (String name : paramNames) {
            dataSet.getDataSetParams().add(new AjDataSetCodeRespVO.Param().setName(name));
        }
        when(dataSetService.getDataSetByCode(setCode)).thenReturn(dataSet);
    }

    private Long createBound(String code, String setCode) {
        AjPrintSaveReqVO reqVO = saveReq(code, CONTENT);
        reqVO.setSetCode(setCode);
        return printService.createPrint(reqVO);
    }

    /**
     * 讀報表行（帶內容，不限型別），繞過 Service 直接看庫裡存了什麼
     */
    private AjReportDO row(Long id) {
        return reportMapper.selectWithContentById(id, ALL_TYPES);
    }

    /**
     * 登記一張 Excel 報表，帶內容和資料集登記：用來驗證列印介面碰不到別的型別
     */
    private AjReportDO insertExcel(String code) {
        AjReportDO excel = new AjReportDO().setCode(code).setName("Excel 報表").setType(AjReportTypeEnum.EXCEL.getType())
                .setDescription("excel 描述").setContent("{\"excel\":1}").setSetCodes(new ArrayList<>(Arrays.asList("s1")));
        excel.setStatus(CommonStatusEnum.ENABLE.getStatus());
        reportMapper.insert(excel);
        return excel;
    }

    /**
     * 斷言報表行沒有任何變化：未刪除，名稱、描述、內容、資料集登記、版本號都與登記時一致
     */
    private void assertExcelUnchanged(AjReportDO expected) {
        AjReportDO actual = row(expected.getId());
        assertNotNull(actual);
        assertEquals(expected.getCode(), actual.getCode());
        assertEquals(expected.getName(), actual.getName());
        assertEquals(expected.getDescription(), actual.getDescription());
        assertEquals(expected.getContent(), actual.getContent());
        assertEquals(expected.getSetCodes(), actual.getSetCodes());
        assertEquals(0, actual.getVersion());
        assertEquals(AjReportTypeEnum.EXCEL.getType(), actual.getType());
    }

    /**
     * 取數請求：版本號取庫裡目前的（同預覽、設計器開啟時詳情返回的），範本不存在（或不在目前租戶）時為 0
     */
    private AjPrintDataReqVO dataReq(Long id, String setParam) {
        AjReportDO print = reportMapper.selectById(id);
        return dataReq(id, print != null ? print.getVersion() : 0, setParam);
    }

    private static AjPrintDesignReqVO designReq(Long id, String content, Integer version) {
        AjPrintDesignReqVO reqVO = new AjPrintDesignReqVO();
        reqVO.setId(id);
        reqVO.setContent(content);
        reqVO.setVersion(version);
        return reqVO;
    }

    private static AjPrintDataReqVO dataReq(Long id, Integer version, String setParam) {
        AjPrintDataReqVO reqVO = new AjPrintDataReqVO();
        reqVO.setId(id);
        reqVO.setVersion(version);
        reqVO.setSetParam(setParam);
        return reqVO;
    }

    @Test
    public void testCreateAndGet() {
        AjPrintSaveReqVO reqVO = saveReq("tpl_a", CONTENT);
        reqVO.setRemark("備註");

        Long id = printService.createPrint(reqVO);

        AjPrintRespVO template = printService.getPrint(id);
        assertEquals("tpl_a", template.getCode());
        assertEquals("發貨單", template.getName());
        assertEquals(CONTENT, template.getContent());
        assertEquals("備註", template.getRemark());
        assertNull(template.getSetCode());
        assertEquals(0, template.getVersion());
        assertNull(printService.getPrint(id + 100));
        assertNull(printService.getPrint(null));
        // 儲存：報表表裡型別為 print 的一行，備註在描述列
        AjReportDO row = row(id);
        assertEquals(AjReportTypeEnum.PRINT.getType(), row.getType());
        assertEquals("備註", row.getDescription());
        assertEquals(CONTENT, row.getContent());
    }

    @Test
    public void testCreate_ignoreIdAndVersion_remarkDefault() {
        // 準備引數：請求夾帶編號、版本號，不傳備註
        AjPrintSaveReqVO reqVO = saveReq("tpl_a", CONTENT);
        reqVO.setId(9999L);
        reqVO.setVersion(5);

        // 呼叫
        Long id = printService.createPrint(reqVO);

        // 斷言：編號由新增生成、版本號取庫列預設值 0；備註未傳時取庫列預設值空串
        assertNotEquals(9999L, id);
        assertNull(row(9999L));
        AjReportDO row = row(id);
        assertEquals(0, row.getVersion());
        assertEquals("", row.getDescription());
        assertEquals("", printService.getPrint(id).getRemark());
    }

    @Test
    public void testCreate_codeUniqueIndexBackstop() {
        // 準備：已有列印範本
        printService.createPrint(saveReq("tpl_a", CONTENT));

        // 呼叫，並斷言：併發時越過編碼預檢查的插入，由同租戶未刪除編碼的唯一索引拒絕
        AjReportDO duplicate = new AjReportDO().setCode("tpl_a").setName("併發").setType(AjReportTypeEnum.PRINT.getType());
        assertThrows(DuplicateKeyException.class, () -> reportMapper.insert(duplicate));
    }

    @Test
    public void testCreate_normalizeContent() {
        // 準備引數：外層帶額外來鍵
        String content = "{\"formatVersion\":1,\"engine\":\"hiprint\",\"x-extra\":[1],"
                + CONTENT.substring(1);

        // 呼叫
        Long id = printService.createPrint(saveReq("tpl_a", content));
        // 斷言：只存 paper、template
        assertEquals(CONTENT, row(id).getContent());
    }

    @Test
    public void testCreate_invalid() {
        printService.createPrint(saveReq("tpl_a", CONTENT));
        assertServiceException(() -> printService.createPrint(saveReq("tpl_a", CONTENT)),
                AJ_PRINT_CODE_DUPLICATE);

        // 內容不合法：帶位置
        String html = CONTENT.replace("\"text\"", "\"html\"");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> printService.createPrint(saveReq("tpl_b", html)));
        assertEquals(AJ_PRINT_CONTENT_INVALID.getCode(), ex.getCode());
        assertTrue(ex.getMessage().contains("template.panels[0].printElements[0].printElementType.type"));
        assertNull(reportMapper.selectMetaByCode("tpl_b"));
    }

    @Test
    public void testCreate_codeDuplicateWithOtherTypes() {
        // 準備：已有 Excel 報表，列印範本與報表共用一個編碼空間
        AjReportDO excel = insertExcel("shared_code");

        // 呼叫，並斷言：新建同編碼的列印範本被拒，沒有多出一行
        assertServiceException(() -> printService.createPrint(saveReq("shared_code", CONTENT)), AJ_PRINT_CODE_DUPLICATE);
        assertEquals(AjReportTypeEnum.EXCEL.getType(), reportMapper.selectMetaByCode("shared_code").getType());
        assertExcelUnchanged(excel);

        // 複製成已有報表的編碼同樣被拒
        Long id = printService.createPrint(saveReq("tpl_a", CONTENT));
        AjPrintCopyReqVO copyReq = new AjPrintCopyReqVO();
        copyReq.setId(id);
        copyReq.setCode("shared_code");
        copyReq.setName("副本");
        assertServiceException(() -> printService.copyPrint(copyReq), AJ_PRINT_CODE_DUPLICATE);
        assertExcelUnchanged(excel);
    }

    @Test
    public void testUpdate_basicInfoOnly_andOptimisticLock() {
        AjPrintSaveReqVO createReq = saveReq("tpl_a", CONTENT);
        createReq.setRemark("舊備註");
        createReq.setSetCode("order_list");
        Long id = printService.createPrint(createReq);
        String savedContent = row(id).getContent();

        // 正常更新：只改名稱（備註不傳即不改）；編碼、型別不變。請求裡夾帶的版式、資料集不寫入，它們只在儲存設計裡改
        AjPrintSaveReqVO updateReq = saveReq("ignored_code", CONTENT.replace("order.orderNo", "order.no"));
        updateReq.setId(id);
        updateReq.setName("新名稱");
        updateReq.setSetCode("other_set");
        updateReq.setVersion(0);
        printService.updatePrint(updateReq);
        AjReportDO updated = row(id);
        assertEquals("tpl_a", updated.getCode());
        assertEquals(AjReportTypeEnum.PRINT.getType(), updated.getType());
        assertEquals("新名稱", updated.getName());
        assertEquals("舊備註", updated.getDescription()); // 備註不傳：不改
        assertEquals(savedContent, updated.getContent());
        assertEquals(Collections.singletonList("order_list"), updated.getSetCodes());
        assertEquals(1, updated.getVersion()); // 版本號由條件更新加一，不取請求裡的
        assertEquals(1, printService.getPrint(id).getVersion()); // 對外的版本號就是報表的版本號

        // 不帶版式也能改基本資訊：不用把內容取回來再提交一遍；備註傳空串即清空（表單清空輸入框時提交空串）
        updateReq.setContent(null);
        updateReq.setSetCode(null);
        updateReq.setName("再改名");
        updateReq.setRemark("");
        updateReq.setVersion(1);
        printService.updatePrint(updateReq);
        assertEquals("再改名", row(id).getName());
        assertEquals("", row(id).getDescription());
        assertEquals(savedContent, row(id).getContent());
        assertEquals(2, row(id).getVersion());

        // 舊版本號再提交：衝突
        assertServiceException(() -> printService.updatePrint(updateReq), AJ_PRINT_VERSION_CONFLICT);
        // 不帶版本號：衝突
        updateReq.setVersion(null);
        assertServiceException(() -> printService.updatePrint(updateReq), AJ_PRINT_VERSION_CONFLICT);
        // 不存在
        updateReq.setId(id + 100);
        updateReq.setVersion(0);
        assertServiceException(() -> printService.updatePrint(updateReq), AJ_PRINT_NOT_EXISTS);
        assertEquals(2, row(id).getVersion());
    }

    @Test
    public void testDesign_andOptimisticLock() {
        AjPrintSaveReqVO createReq = saveReq("tpl_a", CONTENT);
        createReq.setRemark("備註");
        Long id = printService.createPrint(createReq);

        // 正常儲存設計：只改版式，名稱、備註、編碼不動；返回儲存後的版本號
        AjPrintDesignReqVO designReq = designReq(id, CONTENT.replace("order.orderNo", "order.no"), 0);
        assertEquals(1, printService.designPrint(designReq));
        AjReportDO designed = row(id);
        assertTrue(designed.getContent().contains("order.no"));
        assertEquals("tpl_a", designed.getCode());
        assertEquals(createReq.getName(), designed.getName());
        assertEquals("備註", designed.getDescription());
        assertEquals(1, designed.getVersion());

        // 與修改基本資訊共用一個版本號：基本資訊改過之後，設計器手裡的舊版本號衝突
        AjPrintSaveReqVO updateReq = saveReq("tpl_a", null);
        updateReq.setId(id);
        updateReq.setVersion(1);
        printService.updatePrint(updateReq);
        designReq.setVersion(1);
        assertServiceException(() -> printService.designPrint(designReq), AJ_PRINT_VERSION_CONFLICT);
        // 不帶版本號：衝突
        designReq.setVersion(null);
        assertServiceException(() -> printService.designPrint(designReq), AJ_PRINT_VERSION_CONFLICT);
        // 不存在
        assertServiceException(() -> printService.designPrint(designReq(id + 100, CONTENT, 0)), AJ_PRINT_NOT_EXISTS);
        // 內容不合法：不儲存
        assertThrows(ServiceException.class, () -> printService.designPrint(designReq(id,
                CONTENT.replace("\"options\"", "\"options\":{\"formatter\":\"x\"},\"o\""), 2)));
        assertEquals(2, row(id).getVersion());
        assertTrue(row(id).getContent().contains("order.no"));
    }

    @Test
    public void testDelete() {
        Long id = printService.createPrint(saveReq("tpl_a", CONTENT));
        printService.deletePrint(id);
        assertNull(printService.getPrint(id));
        assertServiceException(() -> printService.deletePrint(id), AJ_PRINT_NOT_EXISTS);
        // 邏輯刪除後同編碼可重建
        assertNotNull(printService.createPrint(saveReq("tpl_a", CONTENT)));
    }

    @Test
    public void testDelete_revokesShares() {
        // 準備：一個列印範本，一個不相干的範本
        Long id = printService.createPrint(saveReq("tpl_a", CONTENT));
        Long other = printService.createPrint(saveReq("tpl_b", CONTENT));

        // 呼叫
        printService.deletePrint(id);

        // 斷言：刪除範本即撤銷它的分享（按編碼），別的範本不受影響
        verify(shareService).deleteShareListByReportCode("tpl_a");
        verify(shareService, never()).deleteShareListByReportCode("tpl_b");
        assertNotNull(printService.getPrint(other));

        // 不存在時先拒絕，不碰分享
        reset(shareService);
        assertServiceException(() -> printService.deletePrint(id), AJ_PRINT_NOT_EXISTS);
        verifyNoInteractions(shareService);
    }

    @Test
    public void testCopy() {
        AjPrintSaveReqVO reqVO = saveReq("tpl_a", CONTENT);
        reqVO.setRemark("備註");
        Long id = printService.createPrint(reqVO);
        // 源範本改過一次（版本號 1），審計欄位是早先別人寫的；狀態、下載次數、可見名單、查詢引數都不是預設值
        AjPrintSaveReqVO updateReq = saveReq("tpl_a", null);
        updateReq.setId(id);
        updateReq.setVersion(0);
        printService.updatePrint(updateReq);
        LocalDateTime oldTime = LocalDateTime.of(2020, 1, 1, 0, 0);
        AjReportDO source = new AjReportDO().setId(id)
                .setStatus(CommonStatusEnum.DISABLE.getStatus()).setDownloadCount(7L).setViewScope(1)
                .setViewUserIds(Collections.singletonList(1L)).setViewRoleIds(Collections.singletonList(2L))
                .setSetParam("{\"order_list\":{\"orderNo\":\"SO001\"}}");
        source.setCreator("source_creator").setUpdater("source_updater")
                .setCreateTime(oldTime).setUpdateTime(oldTime);
        reportMapper.updateById(source);

        AjPrintCopyReqVO copyReq = new AjPrintCopyReqVO();
        copyReq.setId(id);
        copyReq.setCode("tpl_copy");
        copyReq.setName("副本");
        Long copyId = printService.copyPrint(copyReq);

        AjReportDO copy = row(copyId);
        assertNotEquals(id, copyId);
        assertEquals("tpl_copy", copy.getCode());
        assertEquals("副本", copy.getName());
        assertEquals(AjReportTypeEnum.PRINT.getType(), copy.getType());
        assertEquals("備註", copy.getDescription());
        assertEquals(CONTENT, copy.getContent());
        assertEquals(0, copy.getVersion()); // 版本號取庫列預設值，不沿用源範本的
        // 審計欄位由新增重新生成，不沿用源範本的
        assertNotEquals("source_creator", copy.getCreator());
        assertNotEquals("source_updater", copy.getUpdater());
        assertTrue(copy.getCreateTime().isAfter(oldTime));
        assertTrue(copy.getUpdateTime().isAfter(oldTime));
        // 狀態、下載次數、可見範圍及名單、查詢引數取庫列預設值，不沿用源範本的
        assertEquals(CommonStatusEnum.ENABLE.getStatus(), copy.getStatus());
        assertEquals(0L, copy.getDownloadCount());
        assertEquals(0, copy.getViewScope());
        assertTrue(copy.getViewUserIds() == null || copy.getViewUserIds().isEmpty());
        assertTrue(copy.getViewRoleIds() == null || copy.getViewRoleIds().isEmpty());
        assertNull(copy.getSetParam());
        // 源範本不受影響
        assertEquals("tpl_a", row(id).getCode());
        assertEquals(1, row(id).getVersion());
        verifyNoInteractions(shareService); // 分享不復制

        assertServiceException(() -> printService.copyPrint(copyReq), AJ_PRINT_CODE_DUPLICATE);
        copyReq.setId(id + 100);
        copyReq.setCode("tpl_other");
        assertServiceException(() -> printService.copyPrint(copyReq), AJ_PRINT_NOT_EXISTS);
    }

    // 分頁用例在 TenantTest 裡：MyBatis Plus 的 count 語句會跨測試上下文快取，放在帶租戶外掛的上下文裡才穩定

    @Test
    public void testGetPrintByCode() {
        Long id = printService.createPrint(saveReq("tpl_a", CONTENT));

        AjPrintRespVO print = printService.getPrintByCode("tpl_a");
        assertEquals(id, print.getId());
        assertEquals(CONTENT, print.getContent());
        // 編碼精確匹配；不存在、為空、已刪除都報不存在
        assertServiceException(() -> printService.getPrintByCode("tpl_"), AJ_PRINT_NOT_EXISTS);
        assertServiceException(() -> printService.getPrintByCode(null), AJ_PRINT_NOT_EXISTS);
        printService.deletePrint(id);
        assertServiceException(() -> printService.getPrintByCode("tpl_a"), AJ_PRINT_NOT_EXISTS);
    }

    @Test
    public void testGetPrintByCode_disabledAndOtherTypeNotExists() {
        Long id = printService.createPrint(saveReq("tpl_a", CONTENT));
        insertExcel("xls_a");

        // 關閉的範本按不存在；重新開啟後可取；管理端按編號仍然讀得到
        reportMapper.updateById(new AjReportDO().setId(id).setStatus(CommonStatusEnum.DISABLE.getStatus()));
        assertServiceException(() -> printService.getPrintByCode("tpl_a"), AJ_PRINT_NOT_EXISTS);
        assertNotNull(printService.getPrint(id));
        reportMapper.updateById(new AjReportDO().setId(id).setStatus(CommonStatusEnum.ENABLE.getStatus()));
        assertEquals(id, printService.getPrintByCode("tpl_a").getId());

        // 其它型別的報表編碼按不存在
        assertServiceException(() -> printService.getPrintByCode("xls_a"), AJ_PRINT_NOT_EXISTS);
    }

    // ========== 關聯資料集 ==========

    @Test
    public void testCreate_dataSetBinding() {
        // 不關聯：空串按不關聯，登記為空陣列
        AjPrintSaveReqVO blank = saveReq("tpl_blank", CONTENT);
        blank.setSetCode("");
        Long blankId = printService.createPrint(blank);
        assertEquals(Collections.emptyList(), row(blankId).getSetCodes());
        assertNull(printService.getPrint(blankId).getSetCode());

        // 關聯：按提交的編碼儲存，不驗證資料集的存在、狀態
        AjPrintSaveReqVO bound = saveReq("tpl_bound", CONTENT);
        bound.setSetCode("missing_set");
        Long boundId = printService.createPrint(bound);
        assertEquals(Collections.singletonList("missing_set"), row(boundId).getSetCodes());
        assertEquals("missing_set", printService.getPrint(boundId).getSetCode());
        verifyNoInteractions(dataSetService);
    }

    @Test
    public void testDesign_dataSetBinding() {
        Long id = createBound("tpl_a", "order_list");
        AjPrintDesignReqVO designReq = designReq(id, CONTENT, 0);

        // 不傳：沿用原關聯
        designReq.setSetCode(null);
        assertEquals(1, printService.designPrint(designReq));
        assertEquals(Collections.singletonList("order_list"), row(id).getSetCodes());
        // 傳同一編碼
        designReq.setVersion(1);
        designReq.setSetCode("order_list");
        assertEquals(2, printService.designPrint(designReq));
        assertEquals(Collections.singletonList("order_list"), row(id).getSetCodes());

        // 改關聯：按提交的編碼儲存，不驗證資料集的存在、狀態
        designReq.setVersion(2);
        designReq.setSetCode("other_set");
        assertEquals(3, printService.designPrint(designReq));
        assertEquals(Collections.singletonList("other_set"), row(id).getSetCodes());
        verifyNoInteractions(dataSetService);

        // 舊版本號解除關聯：衝突，不會清掉有效的關聯
        designReq.setVersion(2);
        designReq.setSetCode("");
        assertServiceException(() -> printService.designPrint(designReq), AJ_PRINT_VERSION_CONFLICT);
        AjReportDO stale = row(id);
        assertEquals(Collections.singletonList("other_set"), stale.getSetCodes());
        assertEquals(3, stale.getVersion());

        // 空串解除關聯：庫裡寫空陣列，版式照常更新
        designReq.setVersion(3);
        designReq.setContent(CONTENT.replace("order.orderNo", "order.no"));
        assertEquals(4, printService.designPrint(designReq));
        AjReportDO unbound = row(id);
        assertEquals(Collections.emptyList(), unbound.getSetCodes());
        assertNull(printService.getPrint(id).getSetCode());
        assertTrue(unbound.getContent().contains("order.no"));
        assertEquals(4, unbound.getVersion());
    }

    @Test
    public void testDataSetBinding_codeWithComma() {
        // 資料集編碼可以含逗號：登記是 JSON 陣列，不能被逗號拆開或拼接
        Long id = createBound("tpl_a", "set,with,comma");
        assertEquals(Collections.singletonList("set,with,comma"), row(id).getSetCodes());
        assertEquals("set,with,comma", printService.getPrint(id).getSetCode());
        assertEquals("set,with,comma", printService.getPrintByCode("tpl_a").getSetCode());

        AjPrintDesignReqVO designReq = designReq(id, CONTENT, 0);
        // 沿用（null）：原樣保留
        designReq.setSetCode(null);
        assertEquals(1, printService.designPrint(designReq));
        assertEquals(Collections.singletonList("set,with,comma"), row(id).getSetCodes());
        // 改綁：另一個含逗號的編碼
        designReq.setVersion(1);
        designReq.setSetCode("a,b");
        assertEquals(2, printService.designPrint(designReq));
        assertEquals(Collections.singletonList("a,b"), row(id).getSetCodes());
        assertEquals("a,b", printService.getPrint(id).getSetCode());
        // 取數按完整編碼，不被拆開
        mockDataSetByCode("a,b", "orderNo");
        when(dataSetService.getDataSetDataPage(eq("a,b"), any())).thenReturn(PageResult.empty());
        printService.getPrintData(dataReq(id, "{\"a,b\":{\"orderNo\":\"SO001\"}}"));
        verify(dataSetService).getDataSetDataPage("a,b", Collections.<String, Object>singletonMap("orderNo", "SO001"));
        // 解綁（空串）：登記清空
        designReq.setVersion(2);
        designReq.setSetCode("");
        assertEquals(3, printService.designPrint(designReq));
        assertEquals(Collections.emptyList(), row(id).getSetCodes());
        assertNull(printService.getPrint(id).getSetCode());
        assertNull(printService.getPrintDataSet(id));
        // 複製帶上含逗號的關聯
        Long boundId = createBound("tpl_b", "x,y");
        AjPrintCopyReqVO copyReq = new AjPrintCopyReqVO();
        copyReq.setId(boundId);
        copyReq.setCode("tpl_b_copy");
        copyReq.setName("副本");
        assertEquals("x,y", printService.getPrint(printService.copyPrint(copyReq)).getSetCode());
    }

    @Test
    public void testCopy_keepDataSetBinding() {
        Long id = createBound("tpl_a", "order_list");
        // 複製：關聯原樣帶上
        AjPrintCopyReqVO copyReq = new AjPrintCopyReqVO();
        copyReq.setId(id);
        copyReq.setCode("tpl_copy");
        copyReq.setName("副本");

        Long copyId = printService.copyPrint(copyReq);
        assertEquals(Collections.singletonList("order_list"), row(copyId).getSetCodes());
        verifyNoInteractions(dataSetService);
    }

    @Test
    public void testGetPrintData() {
        Long id = createBound("tpl_a", "order_list");
        mockDataSetByCode("order_list", "orderNo", "status");
        List<JSONObject> rows = Arrays.asList(new JSONObject().fluentPut("orderNo", "SO001"),
                new JSONObject().fluentPut("orderNo", "SO002"));
        when(dataSetService.getDataSetDataPage(eq("order_list"), any())).thenReturn(new PageResult<>(rows, 0L));

        // 呼叫：請求裡帶了其它資料集、未宣告的引數、分頁引數
        List<JSONObject> result = printService.getPrintData(dataReq(id,
                "{\"order_list\":{\"orderNo\":\"SO001\",\"pageSize\":1,\"loginUserId\":9},\"other_set\":{\"a\":1}}"));

        // 斷言：只按範本關聯的資料集取數，只帶宣告過的引數
        assertEquals(rows, result);
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("orderNo", "SO001");
        verify(dataSetService).getDataSetDataPage("order_list", expected);
        verify(dataSetService, never()).getDataSetDataPage(eq("other_set"), any());

        // 不帶引數：按空引數取數；資料集沒有資料時返回空列表
        when(dataSetService.getDataSetDataPage(eq("order_list"), any())).thenReturn(PageResult.empty());
        assertEquals(Collections.emptyList(), printService.getPrintData(dataReq(id, null)));
        verify(dataSetService).getDataSetDataPage("order_list", Collections.emptyMap());
    }

    @Test
    public void testGetPrintData_templateChangedAfterOpen_rejected() {
        // 準備：預覽頁 A 開啟了關聯 order_list 的範本（版本 0），按訂單號篩選
        Long id = createBound("tpl_a", "order_list");
        mockDataSetByCode("order_list", "orderNo");
        mockDataSetByCode("customer_list", "orderNo");
        AjPrintDataReqVO stale = dataReq(id, "{\"order_list\":{\"orderNo\":\"SO001\"}}");
        assertEquals(0, stale.getVersion());
        // 另一個頁籤把範本改綁到 customer_list 並儲存（版本 1）
        AjPrintDesignReqVO designReq = designReq(id, CONTENT, 0);
        designReq.setSetCode("customer_list");
        assertEquals(1, printService.designPrint(designReq));

        // 呼叫，並斷言：A 帶舊版本號取數，拒絕，不用舊版式、丟掉篩選去取新資料集
        assertServiceException(() -> printService.getPrintData(stale), AJ_PRINT_DATA_VERSION_CHANGED);
        // 呼叫，並斷言：比庫裡新的版本號同樣拒絕
        AjPrintDataReqVO ahead = dataReq(id, null);
        ahead.setVersion(9);
        assertServiceException(() -> printService.getPrintData(ahead), AJ_PRINT_DATA_VERSION_CHANGED);
        verify(dataSetService, never()).getDataSetDataPage(anyString(), any());

        // 呼叫：重新開啟（帶新版本號）按新關聯取數；同一版本反覆取數照常
        when(dataSetService.getDataSetDataPage(eq("customer_list"), any())).thenReturn(PageResult.empty());
        AjPrintDataReqVO reopened = dataReq(id, "{\"customer_list\":{\"orderNo\":\"SO002\"}}");
        assertEquals(1, reopened.getVersion());
        printService.getPrintData(reopened);
        printService.getPrintData(reopened);
        verify(dataSetService, times(2)).getDataSetDataPage("customer_list",
                Collections.<String, Object>singletonMap("orderNo", "SO002"));
    }

    @Test
    public void testGetPrintData_invalid() {
        // 範本不存在、未關聯資料集
        assertServiceException(() -> printService.getPrintData(dataReq(100L, null)), AJ_PRINT_NOT_EXISTS);
        Long unbound = printService.createPrint(saveReq("tpl_unbound", CONTENT));
        assertServiceException(() -> printService.getPrintData(dataReq(unbound, null)), AJ_PRINT_DATA_SET_NOT_BOUND);
        assertNull(printService.getPrintDataSet(unbound));

        // 關聯的資料集已刪除
        Long id = createBound("tpl_a", "order_list");
        when(dataSetService.getDataSetByCode("order_list")).thenReturn(null);
        assertServiceException(() -> printService.getPrintData(dataReq(id, null)), AJ_DATA_SET_NOT_EXISTS);
        assertNull(printService.getPrintDataSet(id));

        // 查詢引數不合法
        mockDataSetByCode("order_list", "orderNo");
        assertServiceException(() -> printService.getPrintData(dataReq(id, "[1]")), AJ_PRINT_SET_PARAM_INVALID, "不是 JSON 物件");
        assertServiceException(() -> printService.getPrintData(dataReq(id, "{")), AJ_PRINT_SET_PARAM_INVALID, "不是合法的 JSON");
        assertServiceException(() -> printService.getPrintData(dataReq(id, "{\"order_list\":1}")),
                AJ_PRINT_SET_PARAM_INVALID, "資料集 order_list 的引數不是 JSON 物件");
        verify(dataSetService, never()).getDataSetDataPage(anyString(), any());
        // 關聯的資料集：返回最少披露的欄位、引數
        assertEquals("order_list", printService.getPrintDataSet(id).getCode());
    }

    // ========== 其它型別的報表：列印介面按不存在處理 ==========

    @Test
    public void testOtherTypeReport_treatedAsNotExists() {
        // 準備：一張 Excel 報表（帶內容、資料集登記），拿它的編號、編碼呼叫全部列印介面
        AjReportDO excel = insertExcel("xls_a");
        Long id = excel.getId();
        AjPrintSaveReqVO updateReq = saveReq("xls_a", CONTENT);
        updateReq.setId(id);
        updateReq.setVersion(0);
        updateReq.setSetCode("evil_set");
        AjPrintCopyReqVO copyReq = new AjPrintCopyReqVO();
        copyReq.setId(id);
        copyReq.setCode("xls_copy");
        copyReq.setName("副本");
        mockDataSetByCode("s1", "p");

        // 呼叫，並斷言：按編號的介面都按不存在
        assertNull(printService.getPrint(id));
        assertServiceException(() -> printService.updatePrint(updateReq), AJ_PRINT_NOT_EXISTS);
        AjPrintDesignReqVO designReq = designReq(id, CONTENT, 0);
        designReq.setSetCode("evil_set");
        assertServiceException(() -> printService.designPrint(designReq), AJ_PRINT_NOT_EXISTS);
        assertServiceException(() -> printService.deletePrint(id), AJ_PRINT_NOT_EXISTS);
        assertServiceException(() -> printService.copyPrint(copyReq), AJ_PRINT_NOT_EXISTS);
        assertServiceException(() -> printService.getPrintDataSet(id), AJ_PRINT_NOT_EXISTS);
        assertServiceException(() -> printService.getPrintData(dataReq(id, 0, null)), AJ_PRINT_NOT_EXISTS);
        // 按編碼的介面、匿名分享的兩個入口（按編號）同樣按不存在
        assertServiceException(() -> printService.getPrintByCode("xls_a"), AJ_PRINT_NOT_EXISTS);
        assertNull(printService.getPrintForShare(id));
        assertServiceException(() -> printService.getPrintDataForShare(id, null), AJ_PRINT_NOT_EXISTS);

        // 斷言：報表沒有變化（沒被改、沒被刪、沒被複制），沒有取數、沒有撤銷分享
        assertExcelUnchanged(excel);
        assertNull(reportMapper.selectMetaByCode("xls_copy"));
        verify(dataSetService, never()).getDataSetDataPage(anyString(), any());
        verifyNoInteractions(shareService);
        // 列印分頁只看得到列印範本：分頁用例在 TenantTest 裡，見 testGetPage_onlyPrintTemplates
    }

    // ========== 匿名分享 ==========

    @Test
    public void testGetPrintForShare() {
        AjPrintSaveReqVO reqVO = saveReq("tpl_a", CONTENT);
        reqVO.setRemark("備註");
        reqVO.setSetCode("order_list");
        Long id = printService.createPrint(reqVO);

        // 呼叫，並斷言：按編號取到完整的範本（版式、關聯的資料集、版本號）
        AjPrintRespVO result = printService.getPrintForShare(id);
        assertEquals(id, result.getId());
        assertEquals("tpl_a", result.getCode());
        assertEquals(CONTENT, result.getContent());
        assertEquals("order_list", result.getSetCode());
        assertEquals("備註", result.getRemark());
        assertEquals(0, result.getVersion());
        // 不存在、為空、已刪除：返回 null，由呼叫方按分享不存在處理
        assertNull(printService.getPrintForShare(id + 100));
        assertNull(printService.getPrintForShare(null));
        printService.deletePrint(id);
        assertNull(printService.getPrintForShare(id));
    }

    @Test
    public void testShareByOldId_afterDeleteAndRecreate_readsNothing() {
        // mock 資料：範本被刪除後用同編碼、同型別重建
        Long oldId = createBound("tpl_a", "order_list");
        printService.deletePrint(oldId);
        Long newId = createBound("tpl_a", "order_list");
        assertNotEquals(oldId, newId);

        // 呼叫，並斷言：權杖裡確認的舊編號讀不到新範本，也不會用它關聯的資料集取數
        assertNull(printService.getPrintForShare(oldId));
        assertServiceException(() -> printService.getPrintDataForShare(oldId, null), AJ_PRINT_NOT_EXISTS);
        verifyNoInteractions(dataSetService);
        // 新編號才讀得到
        assertEquals(newId, printService.getPrintForShare(newId).getId());
    }

    @Test
    public void testShareById_templateDeleted_dataNotExists() {
        // mock 資料：關聯了資料集的範本，驗證權杖之後被刪除
        Long id = createBound("tpl_a", "order_list");
        mockDataSetByCode("order_list", "orderNo");
        printService.deletePrint(id);

        // 呼叫，並斷言：按編號的匿名讀取返回 null，取數得到列印範本不存在，且不取數
        assertNull(printService.getPrintForShare(id));
        assertServiceException(() -> printService.getPrintDataForShare(id, null), AJ_PRINT_NOT_EXISTS);
        verify(dataSetService, never()).getDataSetDataPage(anyString(), any());
    }

    @Test
    public void testGetPrintDataForShare() {
        // 沒繫結資料集：返回空列表，不取數
        Long unboundId = printService.createPrint(saveReq("tpl_unbound", CONTENT));
        assertEquals(Collections.emptyList(), printService.getPrintDataForShare(unboundId, "{\"order_list\":{\"orderNo\":\"SO001\"}}"));
        verifyNoInteractions(dataSetService);

        // 繫結：只取宣告過的引數、只取關聯的資料集；按匿名分享執行
        Long id = createBound("tpl_a", "order_list");
        mockDataSetByCode("order_list", "orderNo");
        List<Boolean> shareFlags = new ArrayList<>();
        List<JSONObject> rows = Collections.singletonList(new JSONObject().fluentPut("orderNo", "SO001"));
        when(dataSetService.getDataSetDataPage(eq("order_list"), any())).thenAnswer(invocation -> {
            shareFlags.add(AjShareSecurityUtils.isShareExecution());
            return new PageResult<>(rows, 1L);
        });

        List<JSONObject> result = printService.getPrintDataForShare(id,
                "{\"order_list\":{\"orderNo\":\"SO001\",\"loginUserId\":9},\"other_set\":{\"a\":1}}");

        assertEquals(rows, result);
        verify(dataSetService).getDataSetDataPage("order_list", Collections.<String, Object>singletonMap("orderNo", "SO001"));
        verify(dataSetService, never()).getDataSetDataPage(eq("other_set"), any());
        assertEquals(Collections.singletonList(true), shareFlags);
        assertFalse(AjShareSecurityUtils.isShareExecution()); // 結束後恢復
        // 不帶引數：按空引數取數
        assertEquals(rows, printService.getPrintDataForShare(id, null));
        verify(dataSetService).getDataSetDataPage("order_list", Collections.emptyMap());

        // 不存在、為空：列印範本不存在；引數不合法照常拒絕
        assertServiceException(() -> printService.getPrintDataForShare(id + 100, null), AJ_PRINT_NOT_EXISTS);
        assertServiceException(() -> printService.getPrintDataForShare(null, null), AJ_PRINT_NOT_EXISTS);
        assertServiceException(() -> printService.getPrintDataForShare(id, "["), AJ_PRINT_SET_PARAM_INVALID, "不是合法的 JSON");
    }

    // ========== 多租戶 ==========

    /**
     * 掛上宿主的租戶外掛的測試配置：同一個 MybatisPlusInterceptor 上加租戶行過濾
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class TenantPluginConfig {

        @Bean
        static BeanPostProcessor tenantMybatisPlusInterceptorPostProcessor() {
            return new BeanPostProcessor() {

                @Override
                public Object postProcessBeforeInitialization(Object bean, String beanName) {
                    if (bean instanceof MybatisPlusInterceptor) {
                        TenantLineInnerInterceptor inner = new TenantLineInnerInterceptor(
                                new TenantDatabaseInterceptor(new TenantProperties()));
                        MyBatisUtils.addInterceptor((MybatisPlusInterceptor) bean, inner, 0);
                    }
                    return bean;
                }

            };
        }

    }

    /**
     * 掛上宿主的租戶外掛，驗證同編碼的範本按租戶隔離
     */
    @Nested
    @NestedTestConfiguration(NestedTestConfiguration.EnclosingConfiguration.OVERRIDE)
    @Import({AjPrintServiceImpl.class, AjReportServiceImpl.class, TenantPluginConfig.class})
    class TenantTest extends BaseDbUnitTest {

        @Resource
        private AjPrintServiceImpl printService;
        @Resource
        private AjReportMapper reportMapper;

        @MockitoBean
        private AjDataSetService dataSetService;
        @MockitoBean
        private AjShareService shareService;
        @MockitoBean
        private SecurityFrameworkService securityFrameworkService;
        @MockitoBean
        private AdminUserApi adminUserApi;
        @MockitoBean
        private RoleApi roleApi;
        @MockitoBean
        private PermissionApi permissionApi;

        @AfterEach
        public void tearDown() {
            TenantContextHolder.clear();
        }

        @Test
        public void testSameCodeIsolatedByTenant() {
            Long id = TenantUtils.execute(TENANT_ID, () -> printService.createPrint(saveReq("tpl_a", CONTENT)));
            // 另一租戶同編碼可以建立
            Long otherId = TenantUtils.execute(OTHER_TENANT_ID,
                    () -> printService.createPrint(saveReq("tpl_a", CONTENT.replace("order.orderNo", "x.y"))));
            assertNotEquals(id, otherId);
            // 同租戶同編碼衝突
            assertServiceException(() -> TenantUtils.execute(TENANT_ID,
                    () -> printService.createPrint(saveReq("tpl_a", CONTENT))), AJ_PRINT_CODE_DUPLICATE);

            // 各租戶只看得到自己的
            TenantUtils.execute(TENANT_ID, () -> {
                assertNotNull(printService.getPrint(id));
                assertNull(printService.getPrint(otherId));
            });
            TenantUtils.execute(OTHER_TENANT_ID, () -> assertTrue(printService.getPrint(otherId).getContent().contains("x.y")));
        }

        @Test
        public void testGetPage() {
            TenantUtils.execute(TENANT_ID, () -> {
                printService.createPrint(saveReq("order_a", CONTENT));
                AjPrintSaveReqVO second = saveReq("order_b", CONTENT);
                second.setName("退貨單");
                second.setRemark("備註");
                second.setSetCode("order_list");
                Long secondId = printService.createPrint(second);
                printService.createPrint(saveReq("other", CONTENT));
                // 庫裡帶預設引數、可見名單：列表不讀這些列（AjReportRespVO 有名單欄位，不能因共用而返回）
                reportMapper.updateById(new AjReportDO().setId(secondId).setSetParam("{\"order_list\":{}}")
                        .setViewScope(1).setViewUserIds(Collections.singletonList(1L))
                        .setViewRoleIds(Collections.singletonList(2L)));

                AjReportPageReqVO pageReq = new AjReportPageReqVO();
                pageReq.setCode("order");
                PageResult<AjReportRespVO> page = printService.getPrintPage(pageReq);
                assertEquals(2, page.getTotal());
                // 排序同大屏、文件：更新時間、編號倒序
                assertEquals("order_b", page.getList().get(0).getCode());

                pageReq.setName("退貨");
                page = printService.getPrintPage(pageReq);
                assertEquals(1, page.getTotal());
                AjReportRespVO row = page.getList().get(0);
                assertEquals("order_b", row.getCode());
                assertEquals("備註", row.getDescription());
                assertEquals(Collections.singletonList("order_list"), row.getSetCodes());
                assertNull(row.getViewScope());
                assertNull(row.getViewUserIds());
                assertNull(row.getViewRoleIds());
                AjReportDO pageRow = reportMapper.selectPage(pageReq, AjReportTypeEnum.PRINT_TYPES).getList().get(0);
                assertNull(pageRow.getContent()); // 列表不讀範本內容；按編號、按編碼取才帶
                assertNull(pageRow.getSetParam());
                assertEquals(CONTENT, printService.getPrint(row.getId()).getContent());
            });
            // 其他租戶看不到
            TenantUtils.execute(OTHER_TENANT_ID, () -> assertTrue(printService
                    .getPrintPage(new AjReportPageReqVO()).getList().isEmpty()));
        }

        @Test
        public void testGetPage_onlyPrintTemplates() {
            // mock 資料：同租戶下一張 Excel 報表和一個列印範本
            TenantUtils.execute(TENANT_ID, () -> {
                AjReportDO excel = new AjReportDO().setCode("xls_a").setName("Excel 報表").setType("excel");
                excel.setStatus(CommonStatusEnum.ENABLE.getStatus());
                reportMapper.insert(excel);
                Long printId = printService.createPrint(saveReq("tpl_a", CONTENT));

                // 呼叫，並斷言：列印分頁只看得到列印範本
                PageResult<AjReportRespVO> page = printService.getPrintPage(new AjReportPageReqVO());
                assertEquals(1, page.getTotal());
                assertEquals(printId, page.getList().get(0).getId());
            });
        }

        @Test
        public void testCrossTenantNotVisible() {
            // 準備：原租戶的範本關聯了資料集
            AjPrintSaveReqVO createReq = saveReq("tpl_a", CONTENT);
            createReq.setSetCode("order_list");
            Long id = TenantUtils.execute(TENANT_ID, () -> printService.createPrint(createReq));

            TenantUtils.execute(OTHER_TENANT_ID, () -> {
                assertServiceException(() -> printService.getPrintByCode("tpl_a"), AJ_PRINT_NOT_EXISTS);
                assertServiceException(() -> printService.deletePrint(id), AJ_PRINT_NOT_EXISTS);
                AjPrintSaveReqVO update = saveReq("tpl_a", CONTENT);
                update.setId(id);
                update.setVersion(0);
                assertServiceException(() -> printService.updatePrint(update), AJ_PRINT_NOT_EXISTS);
                assertServiceException(() -> printService.designPrint(designReq(id, CONTENT, 0)), AJ_PRINT_NOT_EXISTS);
                AjPrintCopyReqVO copy = new AjPrintCopyReqVO();
                copy.setId(id);
                copy.setCode("c");
                copy.setName("c");
                assertServiceException(() -> printService.copyPrint(copy), AJ_PRINT_NOT_EXISTS);
                // 取數：按編號讀不到別的租戶的範本，不會用它關聯的資料集取數
                assertServiceException(() -> printService.getPrintData(dataReq(id, 0, null)), AJ_PRINT_NOT_EXISTS);
                assertServiceException(() -> printService.getPrintDataSet(id), AJ_PRINT_NOT_EXISTS);
                // 匿名分享的兩個入口同樣按編號在目前租戶裡找
                assertNull(printService.getPrintForShare(id));
                assertServiceException(() -> printService.getPrintDataForShare(id, null), AJ_PRINT_NOT_EXISTS);
            });
            verify(dataSetService, never()).getDataSetDataPage(anyString(), any());
            verifyNoInteractions(shareService);
            // 原租戶不受影響
            TenantUtils.execute(TENANT_ID, () -> assertNotNull(printService.getPrint(id)));
        }

    }

}
