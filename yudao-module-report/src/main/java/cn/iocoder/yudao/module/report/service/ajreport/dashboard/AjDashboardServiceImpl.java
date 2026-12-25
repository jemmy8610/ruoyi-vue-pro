package cn.iocoder.yudao.module.report.service.ajreport.dashboard;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.compress.ZipWriter;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.IORuntimeException;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.lang.mutable.MutableLong;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.module.infra.api.file.FileApi;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardDesignRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dashboard.vo.AjDashboardGetDataReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.enums.ajreport.dashboard.AjDashboardExportTypeEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.dashboard.AjDashboardFitModeEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.dashboard.AjDashboardImageWidgetEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.dashboard.AjDashboardTimeLineEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.core.security.AjShareSecurityUtils;
import cn.iocoder.yudao.module.report.framework.ajreport.core.util.AjDashboardImageUtils;
import cn.iocoder.yudao.module.report.framework.ajreport.core.util.AjDashboardZipUtils.ZipContent;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetService;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetDefinitionUtils;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.bo.AjDataSetDefinitionBO;
import cn.iocoder.yudao.module.report.service.ajreport.report.AjReportService;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONWriter;
import com.mzt.logapi.context.LogRecordContext;
import com.mzt.logapi.starter.annotation.LogRecord;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.*;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.filterList;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.enums.LogRecordConstants.*;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DATA_SET_CREATE;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DATA_SET_QUERY;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DATA_SET_SCRIPT;
import static cn.iocoder.yudao.module.report.framework.ajreport.core.util.AjDashboardZipUtils.*;

/**
 * AJ 大屏 Service 實現類，移植自 AJ-Report 的 ReportDashboardServiceImpl
 *
 * 圖表取數同源：直接返回補全時間軸後的資料。源按圖表型別取策略的呼叫是註解掉的，4 個策略也都原樣返回資料，
 * 所以不移植圖表策略，由前端按圖表型別整形
 *
 * 與 AJ 原版的差異：
 * 1. 儲存、匯入、匯出前驗證報表存在且型別是大屏
 *    為什麼不對齊？源儲存時不查報表，任意編碼（包括不存在的、Excel 報表的）都能寫入大屏資料
 * 2. 時間軸補全：資料為空、起止時間不合法、起點晚於終點時原樣返回資料；
 *    匿名分享補全的點數超過 {@link #SHARE_MAX_TIMELINE_POINTS} 時原樣返回資料，管理後台不限制，同源；
 *    分鐘顆粒度（源沒有）管理後台也按該上限
 *    為什麼不對齊？源取 data.get(0) 時資料為空拋下標越界，時間解析失敗得到 null 後拋空指標；先加一步再比較終點，
 *    起點晚於終點、或起止在同一天（月、年）時永遠比不到終點，死迴圈直到記憶體溢位。這裡先比較再加；
 *    匿名分享的起止時間、顆粒度來自訪問者，點數上限是公開連結的資源保護
 * 3. 匯出：ZIP 裡的 dashboard.json 就是庫裡的設計內容 {dashboard, widgets}（擴充套件欄位原樣保留，不補報表編號、編碼、版本號、時間），
 *    不相容 AJ-Report 的檔案結構；圖片只讀取屬於宿主檔案服務的地址，dashboard.json 裡這類圖片地址改寫為 image/&lt;編號&gt;；
 *    匯出方式見 {@link AjDashboardExportTypeEnum}：0 元件改為靜態資料，1 原樣，2 是完整包，附帶資料集定義 dataset.json，需要資料集查詢許可權，
 *    其他取值拒絕；下載次數同步加一，匯出失敗不計數
 *    為什麼不對齊？宿主檔案服務的地址不帶源那樣的檔案編號，改寫後匯入時按編號找到 ZIP 裡的圖片。
 *    dataset.json 是本專案加的，換環境匯入後元件仍能取數；它帶 SQL、指令碼，所以單獨一檔並要求許可權。
 *    源對 0 以外的取值都按 1 處理，這裡避免誤傳的值匯出完整包；源的下載次數是非同步累加
 * 4. 匯入：只接受本專案匯出的 ZIP，dashboard.json 必須是設計內容的結構（dashboard 物件、widgets 元件物件陣列），原樣作為設計內容儲存；
 *    限制條目數和大小、拒絕路徑穿越、驗證檔案型別；圖片地址是 image/&lt;編號&gt; 且 ZIP 裡有該圖片時，重新上傳宿主檔案服務；
 *    帶資料集定義時驗證匯入人的許可權
 *    為什麼不對齊？源按條目名直接解壓到磁碟，沒有條目數、大小、路徑驗證，有 ZIP 炸彈和路徑穿越風險；
 *    宿主沒有源的檔案表，圖片要重新上傳；資料集定義裡有 SQL、指令碼，匯入等同新建資料集，所以要求資料集的新建許可權，含指令碼時還要指令碼許可權
 * 5. 設計器儲存帶報表版本號做樂觀鎖（與修改基本資訊共用一個版本號），並核對開啟時的報表編號；
 *    設計器生成的 {dashboard, widgets} JSON 原樣存在報表行裡（源分主表、元件表），後端只從元件讀出關聯的資料集，儲存是一次原子更新
 *    為什麼不對齊？源不驗證版本號，併發儲存會互相覆蓋
 * 6. 表格元件分頁取數（上游跟進 UP-F23，源沒有）：資料來源分頁並返回真實總數，不補全時間軸，見 {@link #getChartDataPage}
 *    為什麼不對齊？源的表格一次取回全部行，資料量大時請求慢、前端渲染卡頓
 * 7. 大屏適配方式 fitMode（源沒有，對標 DataReport 的 screenMode）：設計內容裡大屏的普通欄位，由設計器顯式儲存（後端不驗證、不兜底），
 *    原樣回讀，隨設計內容一起 ZIP 匯出匯入，取值見 {@link AjDashboardFitModeEnum}
 *
 * @author 芋道原始碼
 */
@Slf4j
@Service
@Validated
public class AjDashboardServiceImpl implements AjDashboardService {

    /**
     * 匿名分享時間軸最多補全的點數，超過時原樣返回資料；管理後台不限制，同源
     *
     * 匿名分享的起止時間、顆粒度來自訪問者，保留上限作為公開連結的資源保護
     * 分鐘顆粒度（源沒有）點數是按小時的 60 倍，管理後台也按這個上限，見 buildTimeLine
     */
    static final int SHARE_MAX_TIMELINE_POINTS = 10000;
    /**
     * 表格元件的圖表型別，同前端元件編碼；只有它可以分頁取數
     */
    private static final String TABLE_CHART_TYPE = "widget-table";
    /**
     * 時間軸起止時間的格式：嚴格解析，2024-02-30 這類不存在的日期視為不合法，不自動修正
     */
    private static final DateTimeFormatter TIME_LINE_RANGE_FORMATTER = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")
            .withResolverStyle(ResolverStyle.STRICT);

    /**
     * 設計內容裡的大屏屬性欄位名
     */
    private static final String KEY_DASHBOARD = "dashboard";
    /**
     * 設計內容裡的元件陣列欄位名
     */
    private static final String KEY_WIDGETS = "widgets";
    /**
     * 元件裡的型別、值欄位名
     */
    private static final String KEY_TYPE = "type";
    private static final String KEY_VALUE = "value";
    /**
     * 元件值裡的渲染屬性、資料屬性欄位名
     */
    private static final String KEY_SETUP = "setup";
    private static final String KEY_DATA = "data";
    /**
     * 大屏屬性裡的背景圖欄位名
     */
    private static final String KEY_BACKGROUND_IMAGE_URL = "backgroundImageUrl";

    /**
     * 元件裡的資料集編號欄位名
     */
    private static final String KEY_SET_CODE = "setCode";
    /**
     * 元件裡的資料型別欄位名
     */
    private static final String KEY_DATA_TYPE = "dataType";
    /**
     * 元件的靜態資料型別值
     */
    private static final String STATIC_DATA = "staticData";

    /**
     * 匯出 JSON 裡圖片地址的字首：圖片打進 ZIP 的 image 目錄，地址改寫為 image/&lt;圖片編號&gt;，匯入時按編號找到圖片重新上傳
     */
    private static final String IMAGE_URL_PREFIX = IMAGE_DIR + "/";

    @Resource
    private AjReportService reportService;
    @Resource
    private AjDataSetService dataSetService;
    @Resource
    private SecurityFrameworkService securityFrameworkService;

    @Resource
    private FileApi fileApi;

    @Override
    public AjDashboardDesignRespVO getDashboardDesign(String reportCode) {
        // 登入入口：按編碼和大屏型別一次取含內容的報表；不存在、不是大屏時返回空物件（沒有報表編號，設計器據此不允許儲存）
        AjReportDO report = reportService.getReportWithContentByCode(reportCode, AjReportTypeEnum.SCREEN.getType());
        if (report == null) {
            return new AjDashboardDesignRespVO();
        }
        // 驗證狀態、可見範圍
        reportService.validateReportViewable(report);
        return buildDesignResp(report);
    }

    @Override
    public AjDashboardDesignRespVO getDashboardForShare(Long reportId) {
        AjReportDO report = reportService.getReportWithContent(reportId, AjReportTypeEnum.SCREEN.getType());
        return report == null ? new AjDashboardDesignRespVO() : buildDesignResp(report);
    }

    /**
     * 按編碼取大屏報表的後設資料，並驗證存在且是大屏：儲存、匯入只用後設資料，不讀內容
     */
    private AjReportDO getDashboardMeta(String reportCode) {
        AjReportDO report = reportService.getReportByCode(reportCode);
        validateDashboardReport(report, reportCode);
        return report;
    }

    /**
     * 把報表行拼成設計詳情：報表編號、編碼、版本號取報表行（還沒儲存過設計時也有）；content 原樣返回庫裡的 {dashboard, widgets}，
     * 還沒儲存過設計時為空，由前端統一解析（dashboardContent.ts）
     *
     * content 是設計器儲存的原文（匯入時是檔案裡的 {dashboard, widgets}，複製報表原樣複製），設計者選擇隨分享公開的快照
     */
    private static AjDashboardDesignRespVO buildDesignResp(AjReportDO report) {
        return new AjDashboardDesignRespVO().setReportId(report.getId()).setReportCode(report.getCode())
                .setVersion(report.getVersion()).setContent(report.getContent());
    }

    /**
     * 解析報表行裡儲存的設計內容 {dashboard, widgets}：匯出時它就是 ZIP 裡的 dashboard.json
     *
     * 設計內容由設計器原樣儲存、不驗證欄位：結構不對（見 {@link #isDashboardContent(JSONObject)}）時讀不出，同未設計
     *
     * @return 設計內容；還沒儲存過設計、或讀不出時返回 null
     */
    private static JSONObject parseContent(AjReportDO report) {
        if (StrUtil.isBlank(report.getContent())) {
            return null;
        }
        try {
            JSONObject root = JSON.parseObject(report.getContent());
            return isDashboardContent(root) ? root : null;
        } catch (JSONException ex) {
            return null;
        }
    }

    /**
     * 是否設計內容的結構：dashboard 是物件，widgets 是陣列且每個元件是物件；其他欄位不看，ZIP 匯入匯出只依賴這些
     */
    private static boolean isDashboardContent(JSONObject root) {
        if (root == null || !(root.get(KEY_DASHBOARD) instanceof JSONObject)) {
            return false;
        }
        Object widgets = root.get(KEY_WIDGETS);
        return widgets instanceof JSONArray
                && ((JSONArray) widgets).stream().allMatch(widget -> widget instanceof JSONObject);
    }

    /**
     * 取物件裡的子物件：設計內容不驗證欄位，元件值等可能是任意 JSON，不是物件時返回 null
     */
    private static JSONObject getObject(JSONObject parent, String key) {
        Object value = parent == null ? null : parent.get(key);
        return value instanceof JSONObject ? (JSONObject) value : null;
    }

    /**
     * 設計內容序列化：值為 null 的鍵也寫出，內容原樣往返
     */
    private static String toJsonString(JSONObject content) {
        return JSON.toJSONString(content, JSONWriter.Feature.WriteMapNullValue);
    }

    @Override
    @LogRecord(type = AJ_DASHBOARD_TYPE, subType = AJ_DASHBOARD_SAVE_SUB_TYPE, bizNo = "{{#report.id}}",
            success = AJ_DASHBOARD_SAVE_SUCCESS)
    public Integer designDashboard(AjDashboardDesignReqVO reqVO) {
        // 1. 驗證報表存在且是大屏、編號與設計器開啟時的一致、目前使用者在可見範圍內：只讀後設資料
        AjReportDO report = getDashboardMeta(reqVO.getReportCode());
        if (ObjUtil.notEqual(report.getId(), reqVO.getReportId())) { // 開啟設計器後，報表被刪除並同編碼重建：舊頁面帶的是舊報表的編號
            throw exception(AJ_REPORT_NOT_EXISTS);
        }
        reportService.validateReportReadable(report);

        // 2. 儲存：設計內容原樣寫入；版本號取請求裡的，與庫裡不一致時不儲存
        Integer newVersion = saveDashboard(report, reqVO.getContent(), reqVO.getVersion());

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("report", report);
        return newVersion;
    }

    /**
     * 儲存大屏：設計內容 {dashboard, widgets} 原樣寫入報表行的 content，一次原子更新；資料集登記由元件推導
     *
     * 內容由設計器決定（可以帶自定義欄位），這裡只讀出元件引用的資料集，不驗證欄位、不補預設、不過濾。
     * 不拆成 create、update 兩個介面：同 AJ-Report 的 POST /reportDashboard。設計器儲存、匯入都走本方法
     *
     * @param report  報表
     * @param content 設計內容 JSON 串
     * @param version 版本號：設計器儲存取請求裡的；匯入取庫裡目前的（覆蓋）
     * @return 儲存後的版本號
     */
    private Integer saveDashboard(AjReportDO report, String content, Integer version) {
        // 1. 資料集登記：元件引用的資料集編碼，按元件順序去重
        Set<String> setCodes = extractSetCodes(content);
        // 2. 按報表編號、版本號更新
        return reportService.updateReportContent(report.getId(), AjReportTypeEnum.SCREEN.getType(), version,
                new AjReportDO().setContent(content).setSetCodes(new ArrayList<>(setCodes)));
    }

    /**
     * 取設計內容裡元件引用的資料集編碼，按元件順序去重：元件在 widgets 陣列裡，資料集編碼在元件的 value.data 裡（見 {@link #extractSetCode}）；
     * 結構不是這樣的元件不引用資料集
     *
     * 內容必須是 JSON 物件：資料集登記依賴能讀出元件，讀不出時拒絕儲存
     */
    private static Set<String> extractSetCodes(String content) {
        JSONObject root;
        try {
            root = JSON.parseObject(content);
        } catch (JSONException ex) {
            throw exception(AJ_DASHBOARD_CONTENT_INVALID);
        }
        if (root == null) {
            throw exception(AJ_DASHBOARD_CONTENT_INVALID);
        }
        Object widgets = root.get(KEY_WIDGETS);
        return widgets instanceof List ? extractSetCodes((List<?>) widgets) : new LinkedHashSet<>();
    }

    /**
     * 取元件引用的資料集編碼，按元件順序去重；儲存時的資料集登記、匯出完整包的資料集定義共用
     */
    private static Set<String> extractSetCodes(List<?> widgets) {
        Set<String> setCodes = new LinkedHashSet<>();
        for (Object widget : widgets) {
            Object value = widget instanceof Map ? ((Map<?, ?>) widget).get(KEY_VALUE) : null;
            Object data = value instanceof Map ? ((Map<?, ?>) value).get(KEY_DATA) : null;
            String setCode = data instanceof Map ? extractSetCode((Map<?, ?>) data) : null;
            if (setCode != null) {
                setCodes.add(setCode);
            }
        }
        return setCodes;
    }

    /**
     * 驗證報表存在且型別是大屏
     *
     * @param report     報表，不存在時為 null
     * @param reportCode 報表編碼，用於錯誤提示
     */
    private static void validateDashboardReport(AjReportDO report, String reportCode) {
        if (report == null) {
            throw exception(AJ_REPORT_NOT_EXISTS);
        }
        if (ObjUtil.notEqual(AjReportTypeEnum.SCREEN.getType(), report.getType())) {
            throw exception(AJ_DASHBOARD_REPORT_TYPE_INVALID, reportCode);
        }
    }

    @Override
    public List<Map<String, Object>> getChartDataList(AjDashboardGetDataReqVO reqVO) {
        // 登入取數：有設計許可權的不限引數（設計器要預覽未儲存的元件）；其餘只接受資料集宣告的引數和分頁引數
        return validateChartDataAccess(reqVO) ? getChartDataList(reqVO, 0)
                : AjShareSecurityUtils.executeWithDeclaredParams(() -> getChartDataList(reqVO, 0));
    }

    @Override
    public List<Map<String, Object>> getChartDataListForShare(AjDashboardGetDataReqVO reqVO) {
        // 按匿名分享取數：不採用呼叫方執行緒裡的後台登入身份，見 AjShareSecurityUtils#executeAsShare
        return AjShareSecurityUtils.executeAsShare(() -> getChartDataList(reqVO, SHARE_MAX_TIMELINE_POINTS));
    }

    private List<Map<String, Object>> getChartDataList(AjDashboardGetDataReqVO reqVO, int maxPoints) {
        PageResult<JSONObject> page = dataSetService.getDataSetDataPage(reqVO.getSetCode(), reqVO.getContextData());
        List<Map<String, Object>> data = new ArrayList<>(page.getList());
        return buildTimeLine(data, reqVO, maxPoints);
    }

    @Override
    public PageResult<Map<String, Object>> getChartDataPage(AjDashboardGetDataReqVO reqVO) {
        return validateChartDataAccess(reqVO) ? getChartDataPage0(reqVO)
                : AjShareSecurityUtils.executeWithDeclaredParams(() -> getChartDataPage0(reqVO));
    }

    @Override
    public PageResult<Map<String, Object>> getChartDataPageForShare(AjDashboardGetDataReqVO reqVO) {
        // 按匿名分享取數：不採用呼叫方執行緒裡的後台登入身份，見 AjShareSecurityUtils#executeAsShare
        return AjShareSecurityUtils.executeAsShare(() -> getChartDataPage0(reqVO));
    }

    /**
     * 驗證登入取數：必須帶報表編碼，報表存在且是大屏，目前使用者在可見範圍內；
     * 沒有大屏設計許可權的，報表必須開啟，資料集必須是該大屏已登記的
     *
     * 只在登入入口呼叫。匿名分享與登入共用同一個請求物件，由分享記錄確定報表，不走這裡
     *
     * @return 目前使用者是否有大屏設計許可權
     */
    private boolean validateChartDataAccess(AjDashboardGetDataReqVO reqVO) {
        if (StrUtil.isBlank(reqVO.getReportCode())) {
            throw exception(AJ_PARAM_REQUIRED, "報表編碼");
        }
        AjReportDO report = reportService.getReportByCode(reqVO.getReportCode());
        validateDashboardReport(report, reqVO.getReportCode());
        boolean design = reportService.validateReportViewable(report);
        if (!design && !CollUtil.contains(report.getSetCodes(), reqVO.getSetCode())) {
            throw exception(AJ_DASHBOARD_DATA_SET_NOT_ALLOWED);
        }
        return design;
    }

    private PageResult<Map<String, Object>> getChartDataPage0(AjDashboardGetDataReqVO reqVO) {
        // 1. 只有表格元件分頁：其餘圖表要按全部資料整形、補全時間軸，只取一頁會畫出不完整的圖
        if (ObjUtil.notEqual(TABLE_CHART_TYPE, reqVO.getChartType())) {
            throw exception(AJ_DASHBOARD_DATA_PAGE_TABLE_ONLY);
        }
        // 2. 分頁取數：表格的行就是資料集的行，不補全時間軸（補出的行不在總數里）
        PageResult<JSONObject> page = dataSetService.getDataSetDataPageWithTotal(reqVO.getSetCode(), reqVO.getContextData());
        return new PageResult<>(new ArrayList<>(page.getList()), page.getTotal());
    }

    /**
     * 按時間顆粒度補全時間軸，移植自源的 buildTimeLine：區間內缺少的時間點補一行，時間欄位為該時間點，其餘欄位為 0
     *
     * @param maxPoints 最多補全的點數，超過時原樣返回資料；小於等於 0 表示不限制（分鐘顆粒度除外，按 {@link #SHARE_MAX_TIMELINE_POINTS}）
     */
    List<Map<String, Object>> buildTimeLine(List<Map<String, Object>> data, AjDashboardGetDataReqVO reqVO, int maxPoints) {
        // 1.1 沒有資料、圖表屬性、查詢引數時不補全
        Map<String, Object> contextData = reqVO.getContextData();
        if (CollUtil.isEmpty(data) || CollUtil.isEmpty(reqVO.getChartProperties()) || CollUtil.isEmpty(contextData)) {
            return data;
        }
        // 1.2 時間區間：contextData 同時帶 startTime、endTime 時以它為準；起止時間不合法時不補全
        LocalDateTime begin = ArrayUtil.get(reqVO.getTimes(), 0);
        LocalDateTime end = ArrayUtil.get(reqVO.getTimes(), 1);
        if (contextData.containsKey("startTime") && contextData.containsKey("endTime")) {
            begin = parseTime(StrUtil.toStringOrNull(contextData.get("startTime")));
            end = parseTime(StrUtil.toStringOrNull(contextData.get("endTime")));
        }
        if (begin == null || end == null) {
            return data;
        }
        // 1.3 時間軸欄位：圖表屬性裡第一個屬性為時間顆粒度的欄位；沒有時不補全
        Map.Entry<String, String> timeProperty = CollUtil.findOne(reqVO.getChartProperties().entrySet(),
                entry -> AjDashboardTimeLineEnum.of(entry.getValue()) != null);
        if (timeProperty == null) {
            return data;
        }
        String field = timeProperty.getKey();
        AjDashboardTimeLineEnum timeLine = AjDashboardTimeLineEnum.of(timeProperty.getValue());
        // 分鐘顆粒度：管理後台也按匿名分享的點數上限，超過時原樣返回資料；時、天、月、年仍同源不限制
        if (timeLine == AjDashboardTimeLineEnum.MINUTE && maxPoints <= 0) {
            maxPoints = SHARE_MAX_TIMELINE_POINTS;
        }

        // 1.4 起點晚於終點（按顆粒度比較）時不補全：源會一直補全到記憶體溢位
        DateTimeFormatter dataFormatter = timeLine.getDataFormatter();
        if (begin.format(dataFormatter).compareTo(end.format(dataFormatter)) > 0) {
            return data;
        }

        // 2. 生成時間軸：從起點按顆粒度逐步加，直到展示格式與終點相同；有點數上限且超過時不補全
        DateTimeFormatter showFormatter = timeLine.getShowFormatter();
        String endShow = end.format(showFormatter);
        List<String> points = new ArrayList<>();
        points.add(begin.format(dataFormatter));
        for (LocalDateTime time = begin; !time.format(showFormatter).equals(endShow); ) {
            time = time.plus(1, timeLine.getUnit());
            points.add(time.format(dataFormatter));
            if (maxPoints > 0 && points.size() > maxPoints) {
                return data;
            }
        }

        // 3. 按時間點取資料行；資料裡沒有的時間點，按第一行的欄位補一行
        // 分鐘顆粒度：資料裡的時間常帶秒（資料庫 datetime/timestamp），先按分鐘歸桶，見 groupRowsByMinute
        Map<String, List<Map<String, Object>>> minuteRows = timeLine == AjDashboardTimeLineEnum.MINUTE
                ? groupRowsByMinute(data, field) : null;
        Map<String, Object> template = data.get(0);
        List<Map<String, Object>> result = new ArrayList<>();
        for (String point : points) {
            List<Map<String, Object>> rows = minuteRows != null ? minuteRows.get(point)
                    : filterList(data, row -> Objects.equals(StrUtil.toStringOrNull(row.get(field)), point));
            if (CollUtil.isNotEmpty(rows)) {
                result.addAll(rows);
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            template.keySet().forEach(key -> row.put(key, key.equals(field) ? point : 0));
            result.add(row);
        }
        return result;
    }

    /**
     * 分鐘顆粒度：資料行按時間欄位所在的分鐘分組，行內時間欄位改為該分鐘（yyyy-MM-dd HH:mm，同補的時間點），其餘欄位不變；
     * 同一分鐘的多行都保留，按原順序；時間認不出的行不參與（同其他顆粒度匹配不上的行）
     *
     * 時間可以是 Date（含 JDBC Timestamp）、LocalDateTime，或帶秒、毫秒、ISO 格式的文字，由 hutool 的 Convert 轉換（時區不換算，取字面時間）
     */
    private static Map<String, List<Map<String, Object>>> groupRowsByMinute(List<Map<String, Object>> data, String field) {
        Map<String, List<Map<String, Object>>> result = new HashMap<>();
        for (Map<String, Object> row : data) {
            LocalDateTime time = Convert.toLocalDateTime(row.get(field), null);
            if (time == null) {
                continue;
            }
            String minute = time.format(DatePattern.NORM_DATETIME_MINUTE_FORMATTER);
            Map<String, Object> copy = new LinkedHashMap<>(row);
            copy.put(field, minute);
            result.computeIfAbsent(minute, key -> new ArrayList<>()).add(copy);
        }
        return result;
    }

    /**
     * 解析時間軸的起止時間，格式 yyyy-MM-dd HH:mm:ss
     *
     * @return 時間；為空、格式不對或日期不存在時返回 null
     */
    private static LocalDateTime parseTime(String time) {
        try {
            return LocalDateTimeUtil.parse(time, TIME_LINE_RANGE_FORMATTER);
        } catch (DateTimeException ex) {
            return null;
        }
    }

    /**
     * 取元件引用的資料集編碼
     *
     * 設計器儲存的元件 data 結構（同 AJ-Report 前端）：{dataType, refreshTime, staticData, dynamicData: {setCode, chartProperties, contextData}}，
     * 資料集編碼在 dynamicData 裡；同時相容直接放在 data 頂層的寫法
     *
     * dynamicData 按 Map 讀取，不要求是 JSONObject
     */
    private static String extractSetCode(Map<?, ?> data) {
        if (data == null) {
            return null;
        }
        // 優先取 dynamicData.setCode
        Object dynamicData = data.get("dynamicData");
        if (dynamicData instanceof Map) {
            Object setCode = ((Map<?, ?>) dynamicData).get(KEY_SET_CODE);
            if (setCode instanceof String && StrUtil.isNotBlank((String) setCode)) {
                return (String) setCode;
            }
        }
        // 其次取頂層的 setCode
        Object setCode = data.get(KEY_SET_CODE);
        return setCode instanceof String && StrUtil.isNotBlank((String) setCode) ? (String) setCode : null;
    }

    @Override
    @LogRecord(type = AJ_DASHBOARD_TYPE, subType = AJ_DASHBOARD_EXPORT_SUB_TYPE, bizNo = "{{#report.id}}",
            success = AJ_DASHBOARD_EXPORT_SUCCESS)
    public byte[] exportDashboard(String reportCode, Integer showDataSet) {
        // 1.1 驗證匯出方式：先於讀取任何資源；不傳按 AJ-Report 預設的「包含資料集」，不認識的取值不按完整包處理
        AjDashboardExportTypeEnum exportType = showDataSet == null ? AjDashboardExportTypeEnum.DYNAMIC
                : AjDashboardExportTypeEnum.of(showDataSet);
        if (exportType == null) {
            throw exception(AJ_DASHBOARD_EXPORT_TYPE_INVALID, showDataSet);
        }
        // 1.2 完整包附帶資料集定義（SQL、指令碼等），額外要求資料集查詢許可權，沒有時拒絕，不降級為其他方式
        if (exportType == AjDashboardExportTypeEnum.WITH_DATA_SET
                && !securityFrameworkService.hasPermission(AJ_DATA_SET_QUERY)) {
            throw exception(AJ_DASHBOARD_EXPORT_PERMISSION_DENIED, AJ_DATA_SET_QUERY);
        }
        // 1.3 驗證報表存在且是大屏（按編碼和大屏型別一次取含內容的報表，不是大屏按不存在處理）、狀態和可見範圍、已設計
        AjReportDO report = reportService.getReportWithContentByCode(reportCode, AjReportTypeEnum.SCREEN.getType());
        if (report == null) {
            throw exception(AJ_REPORT_NOT_EXISTS);
        }
        reportService.validateReportViewable(report);
        JSONObject detail = parseContent(report);
        if (detail == null) { // 還沒儲存過設計，或內容讀不出 {dashboard, widgets}
            throw exception(AJ_DASHBOARD_NOT_DESIGNED);
        }
        // dashboard.json 就是設計內容本身，不補報表行的元資訊；以下只改寫圖片地址、靜態資料，其餘欄位原樣
        JSONObject dashboard = detail.getJSONObject(KEY_DASHBOARD);
        JSONArray widgets = detail.getJSONArray(KEY_WIDGETS);

        // 2.1 匯出資料集定義：只有完整包附帶，按元件引用的資料集匯出
        List<AjDataSetDefinitionBO> dataSetDefinitions = exportType == AjDashboardExportTypeEnum.WITH_DATA_SET
                ? exportDataSetDefinitions(widgets) : Collections.<AjDataSetDefinitionBO>emptyList();

        Path tmpDir = null;
        try {
            tmpDir = Files.createTempDirectory("aj-dashboard-export-");

            // 2.2 匯出圖片：將涉及到的圖片儲存下來（背景圖、圖片類元件）
            Map<String, File> images = new LinkedHashMap<>(); // ZIP 裡的路徑 -> 臨時檔案
            MutableLong totalBytes = new MutableLong(); // 已匯出圖片的總位元組數
            Map<String, String> exported = new HashMap<>(); // 原地址 -> 匯出後的地址，同一個地址只匯出一次
            File imageRoot = tmpDir.toFile();
            if (dashboard.get(KEY_BACKGROUND_IMAGE_URL) instanceof String) {
                dashboard.put(KEY_BACKGROUND_IMAGE_URL, exportImage(dashboard.getString(KEY_BACKGROUND_IMAGE_URL),
                        imageRoot, images, totalBytes, exported));
            }
            for (Object item : widgets) {
                JSONObject widget = (JSONObject) item;
                AjDashboardImageWidgetEnum imageWidget = AjDashboardImageWidgetEnum.of(widget.getString(KEY_TYPE));
                JSONObject setup = getObject(getObject(widget, KEY_VALUE), KEY_SETUP);
                if (imageWidget == null || setup == null) {
                    continue;
                }
                for (String key : imageWidget.getImageKeys()) {
                    if (setup.get(key) instanceof String) {
                        setup.put(key, exportImage(setup.getString(key), imageRoot, images, totalBytes, exported));
                    }
                }
            }

            // 2.3 不含資料集：showDataSet == 0 代表不包含資料集，元件資料改為靜態資料
            if (exportType == AjDashboardExportTypeEnum.STATIC) {
                for (Object item : widgets) {
                    JSONObject data = getObject(getObject((JSONObject) item, KEY_VALUE), KEY_DATA);
                    if (data != null && data.containsKey(KEY_DATA_TYPE)) {
                        data.put(KEY_DATA_TYPE, STATIC_DATA);
                    }
                }
            }

            // 2.4 打包：大屏配置、資料集定義、圖片放在同一個隨機的頂層目錄下；逐條寫入臨時 ZIP，最後讀一次
            String top = IdUtil.fastSimpleUUID().substring(0, 8);
            File zipFile = tmpDir.resolve("export.zip").toFile();
            try (ZipWriter writer = ZipWriter.of(zipFile, StandardCharsets.UTF_8)) {
                writer.add(top + "/" + DASHBOARD_JSON, IoUtil.toUtf8Stream(toJsonString(detail)));
                if (CollUtil.isNotEmpty(dataSetDefinitions)) {
                    writer.add(top + "/" + DATASET_JSON, IoUtil.toStream(JsonUtils.toJsonByte(dataSetDefinitions)));
                }
                images.forEach((path, file) -> writer.add(top + "/" + path, FileUtil.getInputStream(file))); // 寫完即關閉輸入流
            }
            byte[] content = FileUtil.readBytes(zipFile);

            // 3. 累加下載次數
            reportService.increaseDownloadCount(reportCode);

            // 4. 記錄操作日誌上下文
            LogRecordContext.putVariable("report", report);
            return content;
        } catch (IOException | IORuntimeException ex) {
            log.error("[exportDashboard][大屏({}) 匯出失敗]", reportCode, ex);
            throw exception(AJ_DASHBOARD_EXPORT_FAILED, "臨時檔案讀寫失敗");
        } finally {
            if (tmpDir != null) {
                FileUtil.del(tmpDir.toFile());
            }
        }
    }

    /**
     * 匯出元件引用的資料集定義
     */
    private List<AjDataSetDefinitionBO> exportDataSetDefinitions(JSONArray widgets) {
        Set<String> setCodes = extractSetCodes(widgets);
        return setCodes.isEmpty() ? Collections.emptyList() : dataSetService.exportDataSetDefinitionList(setCodes);
    }

    /**
     * 匯出圖片：讀取屬於宿主檔案服務的圖片（見 {@link AjDashboardImageUtils}），寫到臨時目錄的 image/&lt;圖片編號&gt;.&lt;副檔名&gt;，
     * 返回改寫後的地址 image/&lt;圖片編號&gt;；其他地址、讀不到、不是圖片、超過總大小上限的保留原地址
     *
     * @param address  圖片地址
     * @param root     臨時目錄
     * @param images     已匯出的圖片：ZIP 裡的路徑 -> 臨時檔案
     * @param totalBytes 已匯出圖片的總位元組數，寫入成功後累加
     * @param exported 已處理的地址：原地址 -> 匯出後的地址
     * @return 匯出後的地址
     */
    private String exportImage(String address, File root, Map<String, File> images, MutableLong totalBytes,
                               Map<String, String> exported) {
        if (StrUtil.isBlank(address)) {
            return address;
        }
        return exported.computeIfAbsent(address, key -> {
            byte[] content = AjDashboardImageUtils.read(key, MAX_ENTRY_BYTES);
            String ext = detectImageExt(content);
            if (ext == null || totalBytes.get() + content.length > MAX_TOTAL_BYTES) {
                return key;
            }
            String id = IdUtil.randomUUID();
            String path = IMAGE_URL_PREFIX + id + "." + ext;
            images.put(path, FileUtil.writeBytes(content, new File(root, path)));
            totalBytes.add(content.length);
            return IMAGE_URL_PREFIX + id;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @LogRecord(type = AJ_DASHBOARD_TYPE, subType = AJ_DASHBOARD_IMPORT_SUB_TYPE, bizNo = "{{#report.id}}",
            success = AJ_DASHBOARD_IMPORT_SUCCESS)
    public void importDashboard(String reportCode, MultipartFile file) {
        // 1.1 驗證目標報表存在且是大屏、目前使用者在可見範圍內：只讀後設資料，匯入覆蓋原內容
        AjReportDO report = getDashboardMeta(reportCode);
        reportService.validateReportReadable(report);
        // 1.2 驗證檔案非空
        if (file == null || file.isEmpty()) {
            throw exception(AJ_DASHBOARD_IMPORT_FILE_INVALID, "檔案為空");
        }

        Path tmpDir = null;
        try {
            // 2. 解包：只讀預期的條目，圖片落在臨時目錄
            tmpDir = Files.createTempDirectory("aj-dashboard-import-");
            ZipContent content;
            try (InputStream in = file.getInputStream()) {
                content = unzip(in, tmpDir);
            }
            if (content.dashboardJson() == null) {
                throw exception(AJ_DASHBOARD_IMPORT_FILE_INVALID, "缺少 " + DASHBOARD_JSON);
            }

            // 3. 解析：dashboard.json 是設計內容 {dashboard, widgets}，結構不對時整個匯入拒絕，此時還沒有上傳圖片，也沒有任何寫入
            JSONObject detail = parseDashboardJson(content.dashboardJson());
            List<AjDataSetDefinitionBO> dataSetDefinitions = parseDataSetDefinitions(content.dataSetJson());

            // 4. 帶資料集定義時，先驗證匯入人的許可權和定義本身（判斷含指令碼時按匯入同一套驗證，不合法即丟擲）：
            // 沒有許可權或定義不合法就拒絕整個匯入，此時還沒有上傳圖片，也沒有任何寫入
            if (CollUtil.isNotEmpty(dataSetDefinitions)) {
                if (!securityFrameworkService.hasPermission(AJ_DATA_SET_CREATE)) {
                    throw exception(AJ_DASHBOARD_IMPORT_PERMISSION_DENIED, AJ_DATA_SET_CREATE);
                }
                if (dataSetService.containsDataSetDefinitionScript(dataSetDefinitions)
                        && !securityFrameworkService.hasPermission(AJ_DATA_SET_SCRIPT)) {
                    throw exception(AJ_DASHBOARD_IMPORT_PERMISSION_DENIED, AJ_DATA_SET_SCRIPT);
                }
            }

            // 5. 匯入資料集定義：在上傳圖片之前，引用的資料來源在目前租戶不存在等驗證失敗時，外部儲存還沒有寫入；
            // 資料集記錄與大屏在同一個事務裡，之後的步驟失敗時一併回滾
            if (CollUtil.isNotEmpty(dataSetDefinitions)) {
                dataSetService.importDataSetDefinitionList(dataSetDefinitions);
            }

            // 6. 圖片重新上傳到宿主檔案服務，並把配置裡的地址替換成新地址
            replaceImages(detail, content.images());

            // 7. 儲存大屏：替換圖片後的 dashboard.json 原樣作為設計內容，與設計器儲存同一個寫入
            saveDashboard(report, toJsonString(detail), report.getVersion()); // 匯入是覆蓋：按庫裡目前版本更新（版本號照常加一）

            // 8. 記錄操作日誌上下文
            LogRecordContext.putVariable("report", report);
        } catch (IOException ex) {
            log.error("[importDashboard][大屏({}) 匯入失敗]", reportCode, ex);
            throw exception(AJ_DASHBOARD_IMPORT_FILE_INVALID, "臨時檔案讀寫失敗");
        } finally {
            if (tmpDir != null) {
                FileUtil.del(tmpDir.toFile());
            }
        }
    }

    /**
     * 解析 dashboard.json：只接受本專案匯出的結構，即設計內容 {dashboard, widgets}（見 {@link #isDashboardContent(JSONObject)}），
     * 擴充套件欄位原樣保留；不是 JSON 物件、結構不對時按匯入檔案不合法拒絕
     */
    private static JSONObject parseDashboardJson(byte[] json) {
        JSONObject root;
        try {
            root = JSON.parseObject(new String(json, StandardCharsets.UTF_8));
        } catch (JSONException ex) {
            throw exception(AJ_DASHBOARD_IMPORT_FILE_INVALID, DASHBOARD_JSON + " 不是合法的 JSON 物件");
        }
        if (!isDashboardContent(root)) {
            throw exception(AJ_DASHBOARD_IMPORT_FILE_INVALID, DASHBOARD_JSON + " 需要 dashboard 物件和 widgets 元件陣列");
        }
        return root;
    }

    /**
     * 解析 dataset.json：資料集定義是宿主自己的結構，用專用的讀取器一次繫結成物件，文字逐字保留。
     * 不是陣列、元素不是物件、欄位型別不對、末尾有多餘內容時整體拒絕；多餘的欄位忽略；元素為 null 時由匯入驗證拒絕；
     * 內容為 JSON 的 null 時返回 null，呼叫方按沒有資料集定義處理
     */
    private static List<AjDataSetDefinitionBO> parseDataSetDefinitions(byte[] json) {
        try {
            return AjDataSetDefinitionUtils.parseDataSetDefinitions(json);
        } catch (IOException ex) {
            throw exception(AJ_DASHBOARD_IMPORT_FILE_INVALID, DATASET_JSON + " 不是合法的資料集定義");
        }
    }

    /**
     * 將涉及到的圖片路徑替換（1.背景圖，2.圖片類元件）；只上傳配置裡引用到的圖片
     *
     * 源還會把圖片元件 options.setup[4].value 改成新地址，這裡不改：該下標在圖片元件裡是圓角，不是圖片地址；
     * 前端載入大屏時按元件定義重建 options，不讀儲存的 options
     */
    private void replaceImages(JSONObject detail, Map<String, Path> images) throws IOException {
        Map<String, String> uploaded = new HashMap<>(); // 圖片編號 -> 新地址
        JSONObject dashboard = detail.getJSONObject(KEY_DASHBOARD);
        if (dashboard.get(KEY_BACKGROUND_IMAGE_URL) instanceof String) {
            dashboard.put(KEY_BACKGROUND_IMAGE_URL, replaceUrl(dashboard.getString(KEY_BACKGROUND_IMAGE_URL), images, uploaded));
        }
        for (Object item : detail.getJSONArray(KEY_WIDGETS)) {
            JSONObject widget = (JSONObject) item;
            AjDashboardImageWidgetEnum imageWidget = AjDashboardImageWidgetEnum.of(widget.getString(KEY_TYPE));
            JSONObject setup = getObject(getObject(widget, KEY_VALUE), KEY_SETUP);
            if (imageWidget == null || setup == null) {
                continue;
            }
            for (String key : imageWidget.getImageKeys()) {
                if (setup.get(key) instanceof String) {
                    setup.put(key, replaceUrl(setup.getString(key), images, uploaded));
                }
            }
        }
    }

    /**
     * 取匯出檔案裡圖片地址的圖片編號：匯出的地址形如 image/&lt;編號&gt;，編號對應 ZIP 裡 image 目錄下的檔名（不含副檔名）
     *
     * @return 圖片編號；不是這種形式時（外部地址）返回 null
     */
    private static String getImageId(String imageAddress) {
        String address = StrUtil.trim(imageAddress);
        return StrUtil.startWith(address, IMAGE_URL_PREFIX)
                ? StrUtil.emptyToNull(StrUtil.removePrefix(address, IMAGE_URL_PREFIX)) : null;
    }

    /**
     * 替換圖片地址：地址能取到圖片編號（見 {@link #getImageId(String)}）且 ZIP 裡有該圖片時，上傳該圖片並返回新地址；否則保留原地址
     *
     * @param imageAddress 配置裡的圖片地址
     * @param images       ZIP 裡的圖片：圖片編號 -> 解壓後的臨時檔案
     * @param uploaded     本次匯入已上傳的圖片：圖片編號 -> 新地址，同一張圖片被多處引用時只上傳一次
     * @return 新地址
     */
    private String replaceUrl(String imageAddress, Map<String, Path> images, Map<String, String> uploaded) throws IOException {
        // 1.1 取不到圖片編號的地址（空、外部地址），保留原樣
        String fileId = getImageId(imageAddress);
        if (fileId == null) {
            return imageAddress;
        }
        // 1.2 已上傳過的圖片，直接用新地址
        String newUrl = uploaded.get(fileId);
        if (newUrl != null) {
            return newUrl;
        }
        // 2.1 ZIP 裡沒有這張圖片：保留原樣
        Path file = images.get(fileId);
        if (file == null) {
            return imageAddress;
        }
        // 2.2 按檔案頭識別圖片型別，不認副檔名
        byte[] content = Files.readAllBytes(file);
        String ext = detectImageExt(content);
        if (ext == null) {
            throw exception(AJ_DASHBOARD_IMPORT_FILE_INVALID, "圖片 " + fileId + " 不是支援的圖片格式");
        }
        // 2.3 上傳到檔案服務；沒有返回地址時保留原地址
        newUrl = fileApi.createFile(content, fileId + "." + ext);
        if (StrUtil.isBlank(newUrl)) {
            return imageAddress;
        }
        uploaded.put(fileId, newUrl);
        return newUrl;
    }

}
