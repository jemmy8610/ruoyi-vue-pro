package cn.iocoder.yudao.module.report.service.ajreport.print;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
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
import cn.iocoder.yudao.module.report.framework.ajreport.core.print.AjPrintContentValidator;
import cn.iocoder.yudao.module.report.framework.ajreport.core.security.AjShareSecurityUtils;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetService;
import cn.iocoder.yudao.module.report.service.ajreport.report.AjReportService;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONReader;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.util.*;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertSet;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;

/**
 * AJ 列印範本（HiPrint）Service 實現類
 *
 * 列印範本與報表共用 report_aj_report 表（型別 print），有自己的選單、介面、許可權；所有讀寫都帶型別條件，碰不到其它型別的報表。
 * 備註存在描述列，關聯的資料集存在資料集登記裡（至多一個），對外的版本號就是報表行的版本號
 *
 * 範本可選關聯一個資料集，關聯規則：
 * 1. 儲存時不驗證資料集的存在、狀態，按提交的編碼儲存（同 Excel、Word、PDF 範本）；資料集刪除時，取數報資料集不存在
 * 2. 取數只按庫裡儲存的範本關聯，請求不能指定資料集；查詢引數格式同 Word、PDF 預覽 {資料集編碼: {引數名: 值}}，
 *    只取關聯的資料集、且資料集宣告過的引數（同匿名分享取數的引數範圍），其餘忽略。
 *    取數走 {@link AjDataSetService#getDataSetDataPage(String, Map)}，只讀、超時、最大行數、結果快取等限制同其它報表
 * 3. 業務呼叫方（如 MES 條碼）直接傳資料列印，不經過這裡，不受關聯影響
 * 4. 取數帶上開啟預覽、設計器時的範本版本號，與庫裡的不一致時拒絕：另一處改綁資料集或修改版式後，舊頁面不會拿舊版式、
 *    按舊資料集編碼組織的查詢條件去取新資料集的資料（新資料集取不到舊條件，等於不帶條件取數），提示重新開啟
 *
 * @author 芋道原始碼
 */
@Service
@Validated
public class AjPrintServiceImpl implements AjPrintService {

    @Resource
    private AjReportMapper reportMapper;

    @Resource
    private AjReportService reportService;
    @Resource
    private AjDataSetService dataSetService;

    @Override
    public Long createPrint(AjPrintSaveReqVO createReqVO) {
        // 1. 驗證編碼唯一、內容（內容規範化為只含 paper、template）
        validatePrintCodeUnique(createReqVO.getCode());
        String content = AjPrintContentValidator.validateAndNormalize(createReqVO.getContent());

        // 2. 插入：編號由新增生成、版本號取庫列預設值 0；資料集編碼為空串時不關聯；併發建立同編碼時由唯一索引兜底
        AjReportDO print = BeanUtils.toBean(createReqVO, AjReportDO.class, obj -> obj
                .setId(null).setVersion(null).setType(AjReportTypeEnum.PRINT.getType())
                .setDescription(createReqVO.getRemark()).setContent(content)
                .setSetCodes(toSetCodes(createReqVO.getSetCode())));
        reportMapper.insert(print);
        return print.getId();
    }

    @Override
    public void updatePrint(AjPrintSaveReqVO updateReqVO) {
        // 1. 驗證存在、帶版本號
        validatePrintExists(updateReqVO.getId());
        if (updateReqVO.getVersion() == null) {
            throw exception(AJ_PRINT_VERSION_CONFLICT);
        }

        // 2. 按版本號更新名稱、備註：編號、編碼、版本號、版式不寫入（編碼建立後不可改，版式、資料集在儲存設計裡改）；
        //    null 的欄位不更新，備註傳空串即清空
        AjReportDO updateObj = BeanUtils.toBean(updateReqVO, AjReportDO.class, obj -> obj
                .setId(null).setCode(null).setVersion(null).setContent(null)
                .setDescription(updateReqVO.getRemark()));
        if (reportMapper.updateByIdAndVersion(updateObj, updateReqVO.getId(), AjReportTypeEnum.PRINT_TYPES,
                updateReqVO.getVersion()) == 0) {
            throw exception(AJ_PRINT_VERSION_CONFLICT);
        }
    }

    @Override
    public Integer designPrint(AjPrintDesignReqVO reqVO) {
        // 1. 驗證存在、帶版本號、內容
        validatePrintExists(reqVO.getId());
        if (reqVO.getVersion() == null) {
            throw exception(AJ_PRINT_VERSION_CONFLICT);
        }
        String content = AjPrintContentValidator.validateAndNormalize(reqVO.getContent());

        // 2. 按版本號更新：內容、資料集一條語句寫入；名稱、備註不動。
        //    資料集：null 沿用原關聯（null 的欄位不更新），空串解除關聯（寫入空陣列）
        AjReportDO updateObj = new AjReportDO().setContent(content)
                .setSetCodes(reqVO.getSetCode() == null ? null : toSetCodes(reqVO.getSetCode()));
        if (reportMapper.updateByIdAndVersion(updateObj, reqVO.getId(), AjReportTypeEnum.PRINT_TYPES,
                reqVO.getVersion()) == 0) {
            throw exception(AJ_PRINT_VERSION_CONFLICT);
        }
        // 返回新版本號：設計器連續儲存時帶上它，與資料報表、大屏的儲存設計介面一致
        return reqVO.getVersion() + 1;
    }

    @Override
    public void deletePrint(Long id) {
        // 驗證存在
        validatePrintExists(id);
        // 刪除：同一個事務裡撤銷它的分享，再邏輯刪除，見 AjReportService#deleteReport
        reportService.deleteReport(id, AjReportTypeEnum.PRINT_TYPES);
    }

    @Override
    public Long copyPrint(AjPrintCopyReqVO copyReqVO) {
        // 1. 驗證源範本存在、新編碼唯一
        AjReportDO source = validatePrintExists(copyReqVO.getId());
        validatePrintCodeUnique(copyReqVO.getCode());

        // 2. 複製：編碼、名稱取請求；只從源範本帶上備註、內容、資料集關聯，內容同樣規範化，不帶上舊的外層鍵；
        //    其餘列（狀態、下載次數、可見範圍、查詢引數、版本號等）取庫列預設值，審計欄位由宿主按目前使用者填充；分享不復制
        AjReportDO copy = BeanUtils.toBean(copyReqVO, AjReportDO.class, obj -> obj
                .setId(null).setType(AjReportTypeEnum.PRINT.getType()).setDescription(source.getDescription())
                .setContent(AjPrintContentValidator.validateAndNormalize(source.getContent()))
                .setSetCodes(source.getSetCodes()));
        reportMapper.insert(copy);
        return copy.getId();
    }

    private AjReportDO validatePrintExists(Long id) {
        AjReportDO print = id == null ? null : reportMapper.selectWithContentById(id, AjReportTypeEnum.PRINT_TYPES);
        if (print == null) {
            throw exception(AJ_PRINT_NOT_EXISTS);
        }
        return print;
    }

    /**
     * 驗證編碼在目前租戶未刪除的報表、列印範本裡唯一（列印範本與報表共用一張表、一個編碼空間）
     */
    private void validatePrintCodeUnique(String code) {
        if (reportMapper.selectMetaByCode(code) != null) {
            throw exception(AJ_PRINT_CODE_DUPLICATE);
        }
    }

    /**
     * 請求裡的資料集編碼轉成資料集登記：為空（null、空白）時是空陣列，即不關聯
     */
    private static List<String> toSetCodes(String setCode) {
        return StrUtil.isBlank(setCode) ? new ArrayList<>() : new ArrayList<>(Collections.singletonList(setCode));
    }

    /**
     * 範本關聯的資料集編碼；未關聯時返回 null
     */
    private static String getSetCode(AjReportDO print) {
        return CollUtil.getFirst(print.getSetCodes());
    }

    /**
     * 報表行轉成列印範本的響應：備註存在描述列，關聯的資料集是資料集登記的第一個
     */
    private static AjPrintRespVO toRespVO(AjReportDO print) {
        return print == null ? null : BeanUtils.toBean(print, AjPrintRespVO.class,
                respVO -> respVO.setRemark(print.getDescription()).setSetCode(getSetCode(print)));
    }

    @Override
    public AjPrintRespVO getPrint(Long id) {
        return id == null ? null : toRespVO(reportMapper.selectWithContentById(id, AjReportTypeEnum.PRINT_TYPES));
    }

    @Override
    public AjPrintRespVO getPrintByCode(String code) {
        AjReportDO print = StrUtil.isEmpty(code) ? null : reportMapper.selectWithContentByCode(code, AjReportTypeEnum.PRINT_TYPES);
        if (print == null || !CommonStatusEnum.isEnable(print.getStatus())) {
            throw exception(AJ_PRINT_NOT_EXISTS);
        }
        return toRespVO(print);
    }

    @Override
    public PageResult<AjReportRespVO> getPrintPage(AjReportPageReqVO pageReqVO) {
        return BeanUtils.toBean(reportMapper.selectPage(pageReqVO, AjReportTypeEnum.PRINT_TYPES), AjReportRespVO.class);
    }

    @Override
    public AjDataSetCodeRespVO getPrintDataSet(Long id) {
        String setCode = getSetCode(validatePrintExists(id));
        return StrUtil.isBlank(setCode) ? null : dataSetService.getDataSetByCode(setCode);
    }

    @Override
    public List<JSONObject> getPrintData(AjPrintDataReqVO reqVO) {
        // 1.1 驗證範本存在、版本號與開啟時的一致
        AjReportDO print = validatePrintExists(reqVO.getId());
        if (ObjUtil.notEqual(print.getVersion(), reqVO.getVersion())) {
            throw exception(AJ_PRINT_DATA_VERSION_CHANGED);
        }
        // 1.2 驗證已關聯資料集；資料集編碼只取自庫裡的範本
        String setCode = getSetCode(print);
        if (StrUtil.isBlank(setCode)) {
            throw exception(AJ_PRINT_DATA_SET_NOT_BOUND);
        }
        // 2. 取數
        return getPrintData0(setCode, reqVO.getSetParam());
    }

    @Override
    public AjPrintRespVO getPrintForShare(Long id) {
        return getPrint(id);
    }

    @Override
    public List<JSONObject> getPrintDataForShare(Long id, String setParam) {
        // 1. 範本沒有關聯資料集時沒有資料，只展示範本
        AjReportDO print = id == null ? null : reportMapper.selectMetaById(id, AjReportTypeEnum.PRINT_TYPES);
        if (print == null) {
            throw exception(AJ_PRINT_NOT_EXISTS);
        }
        String setCode = getSetCode(print);
        if (StrUtil.isBlank(setCode)) {
            return Collections.emptyList();
        }
        // 2. 按匿名分享取數：不採用呼叫方執行緒裡的後台登入身份，見 AjShareSecurityUtils#executeAsShare
        return AjShareSecurityUtils.executeAsShare(() -> getPrintData0(setCode, setParam));
    }

    /**
     * 按範本關聯的資料集取數：查詢引數只取該資料集、且資料集宣告過的引數
     */
    private List<JSONObject> getPrintData0(String setCode, String setParam) {
        // 1. 驗證資料集存在
        AjDataSetCodeRespVO dataSet = dataSetService.getDataSetByCode(setCode);
        if (dataSet == null) {
            throw exception(AJ_DATA_SET_NOT_EXISTS);
        }

        // 2. 查詢引數：只取關聯的資料集、且資料集宣告過的引數
        Map<String, Object> contextData = new LinkedHashMap<>();
        Object params = parseSetParam(setParam).get(setCode);
        if (params != null && !(params instanceof Map)) {
            throw exception(AJ_PRINT_SET_PARAM_INVALID, "資料集 " + setCode + " 的引數不是 JSON 物件");
        }
        if (params != null) {
            Set<String> allowNames = convertSet(CollUtil.emptyIfNull(dataSet.getDataSetParams()), AjDataSetCodeRespVO.Param::getName);
            ((Map<?, ?>) params).forEach((name, value) -> {
                if (allowNames.contains(String.valueOf(name))) {
                    contextData.put(String.valueOf(name), value);
                }
            });
        }

        // 3. 取數
        PageResult<JSONObject> page = dataSetService.getDataSetDataPage(setCode, contextData);
        return page == null || page.getList() == null ? Collections.emptyList() : page.getList();
    }

    /**
     * 解析查詢引數：形如 {資料集編碼: {引數名: 值}} 的 JSON 物件，同 Word 寬鬆解析，鍵可以不帶引號、可以用單引號
     *
     * @return 為空、JSON 的 null 時返回空物件
     */
    private static Map<?, ?> parseSetParam(String setParam) {
        if (StrUtil.isBlank(setParam)) {
            return Collections.emptyMap();
        }
        try {
            Object parsed = JSON.parse(setParam, JSONReader.Feature.AllowUnQuotedFieldNames);
            if (parsed == null) {
                return Collections.emptyMap();
            }
            if (!(parsed instanceof Map)) {
                throw exception(AJ_PRINT_SET_PARAM_INVALID, "不是 JSON 物件");
            }
            return (Map<?, ?>) parsed;
        } catch (JSONException ex) {
            throw exception(AJ_PRINT_SET_PARAM_INVALID, "不是合法的 JSON");
        }
    }

}
