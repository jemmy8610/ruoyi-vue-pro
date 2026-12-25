package cn.iocoder.yudao.module.report.service.ajreport.dataset;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.common.util.validation.ValidationUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.*;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.dataset.AjDataSetDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.dataset.AjDataSetParamDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.dataset.AjDataSetTransformDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.dataset.AjDataSetMapper;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.dataset.AjDataSetParamMapper;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.dataset.AjDataSetTransformMapper;
import cn.iocoder.yudao.module.report.enums.PermissionConstants;
import cn.iocoder.yudao.module.report.enums.ajreport.dataset.AjDataSetTransformStageEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.dataset.AjDataSetTransformTypeEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.dataset.AjDataSetTypeEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.core.cache.AjDataSetResultCache;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceQuery;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.http.AjHttpExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.http.AjHttpRequestConfig;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc.AjSqlTemplate;
import cn.iocoder.yudao.module.report.framework.ajreport.core.script.AjScriptExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.security.AjShareSecurityUtils;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetDefinitionUtils;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.bo.AjDataSetDefinitionBO;
import cn.iocoder.yudao.module.report.service.ajreport.datasource.AjDataSourceService;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import cn.iocoder.yudao.module.system.api.user.dto.AdminUserRespDTO;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONReader;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;
import com.mzt.logapi.context.LogRecordContext;
import com.mzt.logapi.starter.annotation.LogRecord;
import jakarta.annotation.Resource;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.io.IOException;
import java.util.*;
import java.util.function.Function;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.*;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.enums.LogRecordConstants.*;

/**
 * AJ 資料集 Service 實現類，移植自 AJ-Report 的 DataSetServiceImpl、DataSetParamServiceImpl、DataSetTransformServiceImpl
 *
 * 與 AJ 原版的差異：
 * 1. 新增、修改、複製、測試預覽含 JS、Groovy 指令碼的資料集需要指令碼許可權；沒有指令碼許可權時，修改、測試預覽只能沿用庫裡原有的指令碼
 *    （源只要資料集管理許可權，能編輯資料集就能寫在服務端執行的指令碼）
 *    為什麼不對齊？指令碼在服務端執行、不做沙箱隔離，寫指令碼等同在伺服器上執行任意程式碼，需要單獨授權
 * 2. 修改時版本號必填、編碼不可改（源的樂觀鎖不帶版本號時不生效，編碼只在頁面上禁用）；分頁引數必須是正整數，配置了 sql.max-rows 時 pageSize 不超過它
 *    為什麼不對齊？不帶版本號時併發修改會互相覆蓋；編碼是報表、大屏引用資料集的鍵，只靠頁面禁用擋不住介面修改
 * 3. 狀態用宿主的 status（0 開啟、1 關閉），不用源的 enable_flag（1 啟用、0 禁用）；匯入匯出的定義也只用 status，不認 enableFlag
 *    為什麼不對齊？同宿主約定，狀態統一用 status
 * 4. 編碼唯一由應用層驗證、刪除為邏輯刪除、儲存時引數和轉換按編號比對（diffList）分別新增、修改、刪除
 *    （源是 set_code 唯一索引、物理刪除、先刪後插）
 *    為什麼不對齊？同宿主約定
 * 5. 新增、修改 SQL 資料集時驗證引用的資料來源存在（源儲存時不驗證，取數時才報錯）；匯入、複製同源不驗證
 *    為什麼不對齊？儲存時就提示資料來源不存在，不用等到取數才發現
 * 6. SQL 資料集的 ${引數} 改為 PreparedStatement 繫結值，引數值不再拼進語句（源是文字替換），規則見 {@link AjSqlTemplate}；
 *    舊範本的寫法（引號裡的引數、數字、in 列表）照常可用；驗證指令碼返回的條件片段需要把引數型別宣告為 sql
 *    （沿用已有的開放型別欄位，不改表）。帶驗證規則的引數改為或改離 sql 需要指令碼許可權，它決定指令碼返回值會不會成為 SQL 結構，
 *    儲存、測試預覽同樣驗證，見 {@link #validateScriptUnchanged}。匿名分享取數只接受資料集宣告的引數和分頁引數，見 {@link #filterShareContext}。
 *    HTTP、Elasticsearch SQL 的請求仍按源文字替換。
 *    SQL 第一行寫 --#dynamic 時可用 --#if、--#else、--#for 等註解指令按引數值保留條件、重複表示式（上游跟進 UP-F15），
 *    只操作普通資料集引數、不需要指令碼許可權，引數值和迴圈項仍是繫結值；預覽、正式取數、分享、分頁的總數與當頁共用同一次解析
 *    為什麼不對齊？後台預覽和匿名分享取數都會把訪問者傳來的引數值帶進 SQL，文字替換可以改變語句結構（上游跟進 UP-01）
 * 7. HTTP 請求頭 Accept 允許文字（text/html、text/plain 等，q 大於 0）時按文字接收響應體，須是完整的 JSON（源只認 JSON 型別的響應），
 *    見 {@link AjHttpExecutor#acceptsText}、AjHttpExecutor#parseHttpText
 *    為什麼不對齊？部分介面以 text/html、text/plain 返回 JSON（上游 PR !118、!119）；只在配置了這樣的 Accept 時生效，其餘同源
 *
 * @author 芋道原始碼
 */
@Slf4j
@Service
@Validated
public class AjDataSetServiceImpl implements AjDataSetService {

    /**
     * 指令碼特徵每一項的類別，見 {@link #buildScriptSignature(List, List)}：指令碼轉換、其它轉換（只佔位）、引數驗證規則
     */
    private static final String SIGNATURE_SCRIPT_TRANSFORM = "T";
    /**
     * 其它轉換（如 dict）：只記型別佔位，不記配置，用來比對它與指令碼轉換的先後
     */
    private static final String SIGNATURE_OTHER_TRANSFORM = "N";
    /**
     * 引數的 JS 驗證規則：記引數名和規則
     */
    private static final String SIGNATURE_PARAM_SCRIPT = "P";

    /**
     * 引數型別：SQL 片段。驗證指令碼的返回值作為語句結構拼入 SQL，見 {@link AjSqlTemplate}
     */
    private static final String PARAM_TYPE_SQL = "sql";

    /**
     * 登入使用者變數：目前管理後台登入使用者的編號（Long），SQL 裡寫 ${loginUserId}
     */
    public static final String LOGIN_USER_ID = "loginUserId";
    /**
     * 登入使用者變數：使用者帳號（String），SQL 裡寫 '${loginUsername}'
     */
    public static final String LOGIN_USERNAME = "loginUsername";
    /**
     * 登入使用者變數：使用者暱稱（String），SQL 裡寫 '${loginNickname}'
     */
    public static final String LOGIN_NICKNAME = "loginNickname";
    /**
     * 登入使用者變數：已開啟角色的角色標識（system_role.code）列表，SQL 裡寫 in (${loginRoleCodes})
     */
    public static final String LOGIN_ROLE_CODES = "loginRoleCodes";
    /**
     * 登入使用者變數的引數名：關係型資料來源取數時由服務端寫入，請求引數、引數預設值、前置處理、驗證指令碼都不能改寫
     */
    static final Set<String> LOGIN_PARAM_NAMES = Collections.unmodifiableSet(new LinkedHashSet<>(
            Arrays.asList(LOGIN_USER_ID, LOGIN_USERNAME, LOGIN_NICKNAME, LOGIN_ROLE_CODES)));

    /**
     * 結果快取鍵的序列化：Map 按鍵排序，同樣的引數得到同樣的文字，見 {@link #buildResultCacheKey}
     */
    private static final ObjectMapper CACHE_KEY_MAPPER = JsonMapper.builder()
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();

    @Resource
    private AjDataSetMapper dataSetMapper;
    @Resource
    private AjDataSetParamMapper dataSetParamMapper;
    @Resource
    private AjDataSetTransformMapper dataSetTransformMapper;

    @Resource
    private AjDataSourceService dataSourceService;
    @Resource
    private SecurityFrameworkService securityFrameworkService;

    @Resource
    private AjScriptExecutor scriptExecutor;
    @Resource
    private AjDataSetResultCache dataSetResultCache;

    @Resource
    private AdminUserApi adminUserApi;
    @Resource
    private PermissionApi permissionApi;

    @Override
    @Transactional(rollbackFor = Exception.class)
    @LogRecord(type = AJ_DATA_SET_TYPE, subType = AJ_DATA_SET_CREATE_SUB_TYPE, bizNo = "{{#dataSet.id}}",
            success = AJ_DATA_SET_CREATE_SUCCESS)
    public Long createDataSet(AjDataSetSaveReqVO createReqVO) {
        // 1. 驗證引用的資料來源存在
        validateDataSourceReference(createReqVO.getType(), createReqVO.getSourceCode());

        // 2. 插入資料集及其引數、轉換
        AjDataSetDO dataSet = createDataSet0(createReqVO, true);

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("dataSet", dataSet);
        return dataSet.getId();
    }

    /**
     * 新增資料集及其引數、轉換：頁面新增和匯入共用
     *
     * @param checkScriptPermission 含指令碼時是否驗證指令碼許可權；匯入時由呼叫方負責，傳 false
     */
    private AjDataSetDO createDataSet0(AjDataSetSaveReqVO reqVO, boolean checkScriptPermission) {
        // 1.1 驗證內容
        validateContent(reqVO.getType(), reqVO.getQuery());
        // 1.2 驗證轉換階段
        validateTransformStages(reqVO.getTransforms());
        // 1.3 含指令碼時驗證指令碼許可權
        if (checkScriptPermission && containsScript(reqVO.getParams(), reqVO.getTransforms())) {
            requireScriptPermission();
        }
        // 1.4 驗證編碼唯一
        validateCodeUnique(reqVO.getCode());

        // 2.1 插入資料集：編號由資料庫生成，忽略請求裡的編號；版本號由資料庫預設值置為 0
        AjDataSetDO dataSet = BeanUtils.toBean(reqVO, AjDataSetDO.class).setId(null)
                .setSampleResult(buildSampleResult(reqVO.getSampleResult())).setVersion(null)
                .setCacheTime(ObjUtil.defaultIfNull(reqVO.getCacheTime(), 0));
        dataSetMapper.insert(dataSet);
        // 2.2 插入引數、轉換
        createDataSetParamList(dataSet.getCode(), reqVO.getParams());
        createDataSetTransformList(dataSet.getCode(), reqVO.getTransforms());
        return dataSet;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @LogRecord(type = AJ_DATA_SET_TYPE, subType = AJ_DATA_SET_UPDATE_SUB_TYPE, bizNo = "{{#updateReqVO.id}}",
            success = AJ_DATA_SET_UPDATE_SUCCESS)
    public void updateDataSet(AjDataSetSaveReqVO updateReqVO) {
        // 1.1 驗證存在、版本號必填；編碼不可修改
        AjDataSetDO oldDataSet = validateDataSetExists(updateReqVO.getId());
        if (updateReqVO.getVersion() == null) {
            throw exception(AJ_DATA_SET_VERSION_REQUIRED);
        }
        if (ObjUtil.notEqual(oldDataSet.getCode(), updateReqVO.getCode())) {
            throw exception(AJ_DATA_SET_IMMUTABLE);
        }
        // 1.2 驗證內容、引用的資料來源存在
        validateContent(updateReqVO.getType(), updateReqVO.getQuery());
        validateTransformStages(updateReqVO.getTransforms());
        validateDataSourceReference(updateReqVO.getType(), updateReqVO.getSourceCode());
        // 1.3 驗證引數、轉換的編號在提交裡不重複：重複的編號按編號比對時會互相覆蓋或誤刪明細
        validateChildIdsUnique(updateReqVO.getParams(), AjDataSetSaveReqVO.Param::getId, "引數");
        validateChildIdsUnique(updateReqVO.getTransforms(), AjDataSetSaveReqVO.Transform::getId, "轉換");
        // 1.4 驗證指令碼授權：有指令碼許可權放行；沒有則提交的指令碼必須和庫裡逐條一致
        if (!hasScriptPermission()) {
            validateScriptUnchanged(oldDataSet.getCode(), updateReqVO.getParams(), updateReqVO.getTransforms());
        }

        // 2.1 更新資料集：先更新主表，帶樂觀鎖，版本衝突時丟擲，不會動到引數、轉換
        // 可清空的欄位（描述、資料來源編碼、查詢內容、結果樣例）由 updateForSave 在為 null 時寫入 null
        AjDataSetDO updateObj = BeanUtils.toBean(updateReqVO, AjDataSetDO.class)
                .setSampleResult(buildSampleResult(updateReqVO.getSampleResult()))
                .setCacheTime(ObjUtil.defaultIfNull(updateReqVO.getCacheTime(), 0));
        if (dataSetMapper.updateForSave(updateObj) == 0) {
            throw exception(AJ_DATA_VERSION_CONFLICT);
        }
        // 2.2 更新引數、轉換：按編號比對，新增、修改、刪除
        updateDataSetParamList(oldDataSet.getCode(), updateReqVO.getParams());
        updateDataSetTransformList(oldDataSet.getCode(), updateReqVO.getTransforms());
        // 2.3 釋放結果快取：版本號已變，舊結果本就取不到，這裡只是提前釋放記憶體
        dataSetResultCache.invalidateDataSet(oldDataSet.getId());

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("dataSet", oldDataSet.setName(updateReqVO.getName()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @LogRecord(type = AJ_DATA_SET_TYPE, subType = AJ_DATA_SET_DELETE_SUB_TYPE, bizNo = "{{#id}}",
            success = AJ_DATA_SET_DELETE_SUCCESS)
    public void deleteDataSet(Long id) {
        // 1. 驗證存在
        AjDataSetDO dataSet = validateDataSetExists(id);

        // 2.1 刪除資料集（邏輯刪除）
        dataSetMapper.deleteById(id);
        // 2.2 刪除引數、轉換：一併邏輯刪除，同編碼重新建立時不會帶出舊明細
        deleteDataSetParamBySetCode(dataSet.getCode());
        deleteDataSetTransformBySetCode(dataSet.getCode());
        // 2.3 釋放結果快取：刪除後按編碼取不到資料集，舊結果本就取不到，這裡只是提前釋放記憶體
        dataSetResultCache.invalidateDataSet(id);

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("dataSet", dataSet);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteDataSetList(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return;
        }
        ids.forEach(id -> getSelf().deleteDataSet(id));
    }

    private AjDataSetServiceImpl getSelf() {
        return SpringUtil.getBean(getClass());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @LogRecord(type = AJ_DATA_SET_TYPE, subType = AJ_DATA_SET_COPY_SUB_TYPE, bizNo = "{{#dataSet.id}}",
            success = AJ_DATA_SET_COPY_SUCCESS)
    public Long copyDataSet(AjDataSetCopyReqVO copyReqVO) {
        // 1.1 驗證源資料集存在、新編碼唯一
        AjDataSetDO source = validateDataSetExists(copyReqVO.getId());
        validateCodeUnique(copyReqVO.getCode());
        // 1.2 驗證指令碼許可權：被複制的資料集含指令碼時，複製等於新增一份指令碼，需要指令碼許可權
        List<AjDataSetSaveReqVO.Param> params = BeanUtils.toBean(dataSetParamMapper.selectListBySetCode(source.getCode()),
                AjDataSetSaveReqVO.Param.class);
        List<AjDataSetSaveReqVO.Transform> transforms = BeanUtils.toBean(dataSetTransformMapper.selectListBySetCode(source.getCode()),
                AjDataSetSaveReqVO.Transform.class);
        if (containsScript(params, transforms)) {
            requireScriptPermission();
        }
        // 1.3 驗證轉換的執行階段：庫裡的資料可能繞過了儲存時的驗證，同儲存時報錯，不帶著壞值寫入
        validateTransformStages(transforms);

        // 2.1 複製資料集：版本號由資料庫預設值重設為 0，審計欄位由宿主按目前使用者填充
        AjDataSetDO copy = BeanUtils.toBean(source, AjDataSetDO.class, o -> o.setId(null).setVersion(null)
                .setCode(copyReqVO.getCode()).setName(copyReqVO.getName()));
        copy.clean();
        dataSetMapper.insert(copy);
        // 2.2 複製引數、轉換：已按排序查出，按同樣順序插入（編號不沿用源資料集的）
        createDataSetParamList(copy.getCode(), params);
        createDataSetTransformList(copy.getCode(), transforms);

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("sourceDataSet", source);
        LogRecordContext.putVariable("dataSet", copy);
        return copy.getId();
    }

    private AjDataSetDO validateDataSetExists(Long id) {
        AjDataSetDO dataSet = id == null ? null : dataSetMapper.selectById(id);
        if (dataSet == null) {
            throw exception(AJ_DATA_SET_NOT_EXISTS);
        }
        return dataSet;
    }

    private void validateCodeUnique(String setCode) {
        if (dataSetMapper.selectByCode(setCode) != null) {
            throw exception(AJ_DATA_SET_CODE_DUPLICATE);
        }
    }

    /**
     * SQL 資料集引用的資料來源必須存在（未刪除；關閉的資料來源同取數一樣允許）；HTTP 資料集不需要資料來源
     */
    private void validateDataSourceReference(String setType, String sourceCode) {
        if (AjDataSetTypeEnum.SQL.getType().equals(setType)) {
            dataSourceService.getRequiredDataSourceByCode(sourceCode);
        }
    }

    /**
     * 引數、轉換的編號在同一次提交裡不能重複（新增項編號為空，不參與）
     */
    private static <T> void validateChildIdsUnique(List<T> items, Function<T, Long> idFunc, String childName) {
        Set<Long> ids = new HashSet<>();
        for (Long id : convertList(items, idFunc, Objects::nonNull)) {
            if (!ids.add(id)) {
                throw exception(AJ_DATA_SET_CHILD_ID_DUPLICATE, childName, id);
            }
        }
    }

    // ==================== 子表（資料集引數） ====================

    /**
     * 新增資料集引數：編號不採用提交的值（複製、匯入時來自其它資料集）
     */
    private void createDataSetParamList(String setCode, List<AjDataSetSaveReqVO.Param> params) {
        List<AjDataSetParamDO> list = buildDataSetParamList(setCode, params);
        if (CollUtil.isEmpty(list)) {
            return;
        }
        list.forEach(param -> param.setId(null));
        dataSetParamMapper.insertBatch(list);
    }

    /**
     * 更新資料集引數：按編號和庫裡的比對，匹配的修改，其餘新增；庫裡有、提交裡沒有的邏輯刪除
     */
    private void updateDataSetParamList(String setCode, List<AjDataSetSaveReqVO.Param> params) {
        // 第一步，對比新老資料，獲得新增、修改、刪除的列表
        List<AjDataSetParamDO> newList = buildDataSetParamList(setCode, params);
        List<AjDataSetParamDO> oldList = dataSetParamMapper.selectListBySetCode(setCode);
        List<List<AjDataSetParamDO>> diffList = diffList(oldList, newList,
                (oldVal, newVal) -> ObjUtil.equal(oldVal.getId(), newVal.getId()));

        // 第二步，批次新增、修改、刪除
        // 新增項帶的編號不屬於本資料集（庫裡沒有匹配上），置空後插入
        if (CollUtil.isNotEmpty(diffList.get(0))) {
            diffList.get(0).forEach(param -> param.setId(null));
            dataSetParamMapper.insertBatch(diffList.get(0));
        }
        // 可清空的欄位（含驗證規則）在 DO 上宣告為 FieldStrategy.ALWAYS，清空時不會留在庫裡
        if (CollUtil.isNotEmpty(diffList.get(1))) {
            dataSetParamMapper.updateBatch(diffList.get(1));
        }
        if (CollUtil.isNotEmpty(diffList.get(2))) {
            dataSetParamMapper.deleteByIds(convertList(diffList.get(2), AjDataSetParamDO::getId));
        }
    }

    /**
     * 刪除資料集引數（邏輯刪除）
     */
    private void deleteDataSetParamBySetCode(String setCode) {
        dataSetParamMapper.deleteBySetCode(setCode);
    }

    /**
     * 構建資料集引數：排序按提交順序從 1 起；是否必填為空時按必填處理（同 AJ-Report 的 requiredFlag 預設 1）
     */
    private static List<AjDataSetParamDO> buildDataSetParamList(String setCode, List<AjDataSetSaveReqVO.Param> params) {
        List<AjDataSetParamDO> list = new ArrayList<>();
        if (params == null) {
            return list;
        }
        for (int i = 0; i < params.size(); i++) {
            AjDataSetSaveReqVO.Param param = params.get(i);
            AjDataSetParamDO paramDO = new AjDataSetParamDO().setSetCode(setCode)
                    .setName(param.getName()).setDescription(param.getDescription())
                    .setType(param.getType()).setSampleValue(param.getSampleValue())
                    .setRequired(!Boolean.FALSE.equals(param.getRequired()))
                    .setValidationScript(param.getValidationScript())
                    .setSort(i + 1);
            paramDO.setId(param.getId());
            list.add(paramDO);
        }
        return list;
    }

    // ==================== 子表（資料集轉換） ====================

    /**
     * 新增資料集轉換：編號不採用提交的值（複製、匯入時來自其它資料集）
     */
    private void createDataSetTransformList(String setCode, List<AjDataSetSaveReqVO.Transform> transforms) {
        List<AjDataSetTransformDO> list = buildDataSetTransformList(setCode, transforms);
        if (CollUtil.isEmpty(list)) {
            return;
        }
        list.forEach(transform -> transform.setId(null));
        dataSetTransformMapper.insertBatch(list);
    }

    /**
     * 更新資料集轉換：按編號和庫裡的比對，匹配的修改（含順序號），其餘新增；庫裡有、提交裡沒有的邏輯刪除
     */
    private void updateDataSetTransformList(String setCode, List<AjDataSetSaveReqVO.Transform> transforms) {
        // 第一步，對比新老資料，獲得新增、修改、刪除的列表
        List<AjDataSetTransformDO> newList = buildDataSetTransformList(setCode, transforms);
        List<AjDataSetTransformDO> oldList = dataSetTransformMapper.selectListBySetCode(setCode);
        List<List<AjDataSetTransformDO>> diffList = diffList(oldList, newList,
                (oldVal, newVal) -> ObjUtil.equal(oldVal.getId(), newVal.getId()));

        // 第二步，批次新增、修改、刪除
        // 新增項帶的編號不屬於本資料集（庫裡沒有匹配上），置空後插入
        if (CollUtil.isNotEmpty(diffList.get(0))) {
            diffList.get(0).forEach(transform -> transform.setId(null));
            dataSetTransformMapper.insertBatch(diffList.get(0));
        }
        // 轉換指令碼在 DO 上宣告為 FieldStrategy.ALWAYS，清空時不會留在庫裡
        if (CollUtil.isNotEmpty(diffList.get(1))) {
            dataSetTransformMapper.updateBatch(diffList.get(1));
        }
        if (CollUtil.isNotEmpty(diffList.get(2))) {
            dataSetTransformMapper.deleteByIds(convertList(diffList.get(2), AjDataSetTransformDO::getId));
        }
    }

    /**
     * 刪除資料集轉換（邏輯刪除）
     */
    private void deleteDataSetTransformBySetCode(String setCode) {
        dataSetTransformMapper.deleteBySetCode(setCode);
    }

    /**
     * 構建資料集轉換：排序按提交順序從 1 起，即執行順序；階段已由 {@link #validateTransformStages(List)} 驗證
     */
    private static List<AjDataSetTransformDO> buildDataSetTransformList(String setCode,
                                                                        List<AjDataSetSaveReqVO.Transform> transforms) {
        List<AjDataSetTransformDO> list = new ArrayList<>();
        if (transforms == null) {
            return list;
        }
        for (int i = 0; i < transforms.size(); i++) {
            AjDataSetSaveReqVO.Transform transform = transforms.get(i);
            AjDataSetTransformDO transformDO = new AjDataSetTransformDO().setSetCode(setCode)
                    .setType(transform.getType()).setTransformScript(transform.getTransformScript())
                    .setStage(AjDataSetTransformStageEnum.of(transform.getStage()).getStage()) // 空白按後置寫入
                    .setSort(i + 1);
            transformDO.setId(transform.getId());
            list.add(transformDO);
        }
        return list;
    }

    /**
     * 構建結果樣例：只留第一行，同源；不是 JSON 陣列時保持原樣
     */
    private static String buildSampleResult(String sampleResult) {
        if (StrUtil.isBlank(sampleResult)) {
            return sampleResult;
        }
        JsonNode rows = JsonUtils.parseTreeQuietly(sampleResult);
        if (rows == null || !rows.isArray() || rows.size() <= 1) {
            return sampleResult;
        }
        return "[" + rows.get(0) + "]";
    }

    /**
     * 驗證 HTTP 請求資訊必須是帶 apiUrl 的 JSON 物件；資料集型別、轉換型別由 VO 的 @InEnum 驗證。
     * 同源：請求方式、字典轉換配置不在儲存時驗證，執行時再報錯
     */
    private void validateContent(String setType, String query) {
        if (AjDataSetTypeEnum.HTTP.getType().equals(setType)) {
            AjHttpRequestConfig config = AjHttpRequestConfig.of(parseHttpDataSetConfig(query));
            if (StrUtil.isBlank(config.getApiUrl())) {
                throw exception(AJ_DATA_SET_HTTP_CONFIG_INVALID, "apiUrl 不能為空");
            }
        }
    }

    /**
     * 驗證資料轉換的執行階段：取值合法；前置處理只支援 js、javaBean 指令碼（輸入、輸出是查詢引數），dict 只用於結果轉換
     */
    private static void validateTransformStages(List<AjDataSetSaveReqVO.Transform> transforms) {
        if (CollUtil.isEmpty(transforms)) {
            return;
        }
        for (AjDataSetSaveReqVO.Transform transform : transforms) {
            AjDataSetTransformStageEnum stage = AjDataSetTransformStageEnum.of(transform.getStage());
            if (stage == null) {
                throw exception(AJ_DATA_SET_TRANSFORM_STAGE_INVALID, transform.getStage());
            }
            AjDataSetTransformTypeEnum type = AjDataSetTransformTypeEnum.of(transform.getType());
            if (stage == AjDataSetTransformStageEnum.BEFORE && (type == null || !type.isScript())) {
                throw exception(AJ_DATA_SET_TRANSFORM_STAGE_INVALID, "前置處理只支援 js、javaBean 指令碼");
            }
        }
    }

    private static void validateSetType(String setType) {
        if (AjDataSetTypeEnum.of(setType) == null) {
            throw exception(AJ_DATA_SET_TYPE_NOT_SUPPORTED, setType);
        }
    }

    /**
     * 解析 HTTP 資料集的請求資訊：query 必須是 JSON 物件，含 apiUrl、method、header、body。
     * 同源用 fastjson 解析，接受 AJ 接受的寬鬆寫法；由 {@link AjHttpRequestConfig#of} 轉換時，
     * 請求頭、請求體寫成 JSON 物件時得到其 JSON 文字，同源
     *
     * @param query 請求資訊 JSON
     * @return 請求資訊 JSON 物件
     */
    private static JSONObject parseHttpDataSetConfig(String query) {
        if (StrUtil.isBlank(query)) {
            throw exception(AJ_DATA_SET_HTTP_CONFIG_INVALID, "請求資訊不能為空");
        }
        JSONObject config;
        try {
            config = JSON.parseObject(query, JSONReader.Feature.AllowUnQuotedFieldNames);
        } catch (RuntimeException ex) { // 不是 JSON，或是陣列等非物件
            config = null;
        }
        if (config == null) {
            throw exception(AJ_DATA_SET_HTTP_CONFIG_INVALID, "請求資訊不是合法的 JSON 物件");
        }
        return config;
    }

    /**
     * 目前使用者是否有指令碼許可權（report:aj:data-set:script）
     */
    private boolean hasScriptPermission() {
        return securityFrameworkService.hasPermission(PermissionConstants.AJ_DATA_SET_SCRIPT);
    }

    /**
     * 驗證目前使用者有指令碼許可權，沒有則丟擲
     */
    private void requireScriptPermission() {
        if (!hasScriptPermission()) {
            throw exception(AJ_DATA_SET_SCRIPT_FORBIDDEN);
        }
    }

    /**
     * 是否指令碼轉換：js、javaBean（Groovy）型別，且指令碼非空；dict 不算指令碼
     */
    private static boolean isScriptTransform(String type, String transformScript) {
        AjDataSetTransformTypeEnum typeEnum = AjDataSetTransformTypeEnum.of(type);
        return typeEnum != null && typeEnum.isScript() && StrUtil.isNotBlank(transformScript);
    }

    /**
     * 是否含指令碼：任一引數的 JS 驗證規則非空，或任一轉換是指令碼轉換。空元素跳過（請求會先經 VO 的 @NotNull 攔下）
     */
    private static boolean containsScript(List<AjDataSetSaveReqVO.Param> params, List<AjDataSetSaveReqVO.Transform> transforms) {
        if (CollUtil.isNotEmpty(params) && anyMatch(params,
                param -> param != null && StrUtil.isNotBlank(param.getValidationScript()))) {
            return true;
        }
        return CollUtil.isNotEmpty(transforms) && anyMatch(transforms,
                transform -> transform != null && isScriptTransform(transform.getType(), transform.getTransformScript()));
    }

    /**
     * 指令碼特徵裡的執行階段：空白按後置，不認識的取值原樣保留（不會與合法取值相等）
     */
    private static String normalizeStage(String stage) {
        AjDataSetTransformStageEnum stageEnum = AjDataSetTransformStageEnum.of(stage);
        return stageEnum != null ? stageEnum.getStage() : stage;
    }

    /**
     * 引數型別是否宣告為 SQL 片段：去掉首尾空白後忽略大小寫等於 sql（型別是開放字串，頁面可手工輸入）
     */
    private static boolean isSqlFragmentType(String type) {
        return PARAM_TYPE_SQL.equalsIgnoreCase(StrUtil.trim(type));
    }

    /**
     * 沒有指令碼許可權的人修改、測試預覽已有資料集：提交的指令碼內容必須和庫裡一致，見 {@link #buildScriptSignature(List, List)}。
     * 多一條、少一條、改一個字、調整指令碼轉換之間或與 dict 之間的順序都算變化；帶驗證規則的引數改為或改離 sql 型別、
     * 指令碼在前置處理與後置轉換之間搬移也算
     */
    private void validateScriptUnchanged(String setCode, List<AjDataSetSaveReqVO.Param> params,
                                         List<AjDataSetSaveReqVO.Transform> transforms) {
        // 1. 庫裡的指令碼特徵
        List<String> oldSignature = buildScriptSignature(
                convertList(dataSetParamMapper.selectListBySetCode(setCode),
                        item -> new String[]{item.getName(), item.getValidationScript(), item.getType()}),
                convertList(dataSetTransformMapper.selectListBySetCode(setCode),
                        item -> new String[]{item.getType(), item.getTransformScript(), item.getStage()}));
        // 2. 提交的指令碼特徵
        List<String> newSignature = buildScriptSignature(
                convertList(params, item -> new String[]{item.getName(), item.getValidationScript(), item.getType()}),
                convertList(transforms, item -> new String[]{item.getType(), item.getTransformScript(), item.getStage()}));
        // 3. 不一致即視為修改了指令碼
        if (ObjUtil.notEqual(oldSignature, newSignature)) {
            throw exception(AJ_DATA_SET_SCRIPT_FORBIDDEN);
        }
    }

    /**
     * 構建指令碼特徵。比對指令碼本身，以及指令碼在轉換鏈裡的位置：
     * 1. 轉換鏈裡有指令碼轉換（js、javaBean 且指令碼非空）時，按執行順序記錄每一個轉換：指令碼轉換記型別、指令碼；
     *    其它轉換（dict 等）只記型別佔位，不記配置（字典配置不是指令碼，可以改）。每個轉換都記執行階段（空白按後置），
     *    前置、後置之間搬移會改變指令碼的輸入輸出，算修改。
     *    所以 dict 與指令碼轉換之間的先後調整、在鏈裡增刪 dict 都算修改（會改變指令碼的輸入或輸出）；
     *    鏈裡沒有指令碼轉換時 dict 不影響任何指令碼，不參與
     * 2. 引數的 JS 驗證規則按「引數名 + 規則 + 是否 SQL 片段」排序後比對，引數的先後順序不影響。
     *    是否 SQL 片段決定指令碼返回值會不會成為 SQL 結構，見 {@link #isSqlFragmentType(String)}；
     *    只記規範化後的是否，int 與空等普通型別之間的修改不算；沒有驗證規則的引數不參與
     * 每一項按「長度:內容」拼接（見 {@link #buildSignatureEntry(String...)}），引數名、指令碼里帶換行也不會和相鄰欄位混淆
     *
     * @param params     [引數名, 驗證規則, 引數型別]
     * @param transforms [轉換型別, 轉換指令碼, 執行階段]，已按執行順序排列
     * @return 指令碼特徵
     */
    private static List<String> buildScriptSignature(List<String[]> params, List<String[]> transforms) {
        // 1. 轉換鏈：有指令碼轉換時保持執行順序，記錄每個轉換的位置
        List<String> signature = new ArrayList<>();
        if (anyMatch(transforms, transform -> isScriptTransform(transform[0], transform[1]))) {
            for (String[] transform : transforms) {
                String stage = normalizeStage(transform[2]);
                signature.add(isScriptTransform(transform[0], transform[1])
                        ? buildSignatureEntry(SIGNATURE_SCRIPT_TRANSFORM, transform[0], transform[1], stage)
                        : buildSignatureEntry(SIGNATURE_OTHER_TRANSFORM, transform[0], stage));
            }
        }
        // 2. 引數驗證規則：排序後追加，與引數順序無關
        List<String> paramEntries = new ArrayList<>();
        for (String[] param : params) {
            if (StrUtil.isNotBlank(param[1])) {
                paramEntries.add(buildSignatureEntry(SIGNATURE_PARAM_SCRIPT, param[0], param[1],
                        String.valueOf(isSqlFragmentType(param[2]))));
            }
        }
        Collections.sort(paramEntries);
        signature.addAll(paramEntries);
        return signature;
    }

    /**
     * 指令碼特徵的一項：各部分按「長度:內容」拼接，null 按空串。
     * 不能用分隔符直接拼接：引數名 "p\nA"、規則 "B" 和引數名 "p"、規則 "A\nB" 拼出來一樣，會把改過的規則當成沒改
     */
    private static String buildSignatureEntry(String... parts) {
        StringBuilder entry = new StringBuilder();
        for (String part : parts) {
            String value = StrUtil.nullToEmpty(part);
            entry.append(value.length()).append(':').append(value);
        }
        return entry.toString();
    }

    @Override
    public AjDataSetRespVO getDataSetDetail(Long id) {
        AjDataSetDO dataSet = id == null ? null : dataSetMapper.selectById(id);
        if (dataSet == null) {
            return null;
        }
        List<AjDataSetParamDO> params = dataSetParamMapper.selectListBySetCode(dataSet.getCode());
        List<AjDataSetTransformDO> transforms = dataSetTransformMapper.selectListBySetCode(dataSet.getCode());
        return BeanUtils.toBean(dataSet, AjDataSetRespVO.class)
                .setParams(BeanUtils.toBean(params, AjDataSetSaveReqVO.Param.class))
                .setTransforms(BeanUtils.toBean(transforms, AjDataSetSaveReqVO.Transform.class));
    }

    @Override
    public PageResult<AjDataSetDO> getDataSetPage(AjDataSetPageReqVO pageReqVO) {
        return dataSetMapper.selectPage(pageReqVO);
    }

    @Override
    public List<AjDataSetDO> getDataSetListByStatus(Integer status) {
        return dataSetMapper.selectListByStatus(status);
    }

    @Override
    public AjDataSetCodeRespVO getDataSetByCode(String setCode) {
        AjDataSetDO dataSet = StrUtil.isBlank(setCode) ? null : dataSetMapper.selectByCode(setCode);
        if (dataSet == null) {
            return null;
        }
        List<AjDataSetParamDO> params = dataSetParamMapper.selectListBySetCode(dataSet.getCode());
        return new AjDataSetCodeRespVO().setCode(dataSet.getCode()).setName(dataSet.getName())
                .setDescription(dataSet.getDescription()).setType(dataSet.getType())
                .setSampleFields(parseSampleResultFields(dataSet.getSampleResult()))
                .setDataSetParams(BeanUtils.toBean(params, AjDataSetCodeRespVO.Param.class));
    }

    /**
     * 結果樣例第一行的欄位名集合，同源；同 fastjson 1.x API 的寬鬆解析，鍵可以不帶引號、可以用單引號
     */
    private static Set<String> parseSampleResultFields(String sampleResult) {
        if (StrUtil.isBlank(sampleResult)) {
            return null;
        }
        try {
            JSONArray rows = JSON.parseArray(sampleResult, JSONReader.Feature.AllowUnQuotedFieldNames);
            if (rows != null && !rows.isEmpty()) {
                return rows.getJSONObject(0).keySet();
            }
        } catch (RuntimeException ex) {
            log.warn("[parseSampleResultFields][結果樣例無法解析：{}]", ex.getMessage());
        }
        return null;
    }

    @Override
    public AjDataSetTestRespVO testDataSet(AjDataSetTestReqVO testReqVO) {
        // 1.1 驗證指令碼許可權：請求裡出現 JS/Groovy 轉換或 JS 驗證規則時，測試預覽會執行指令碼，需要指令碼許可權；
        // 例外：有修改許可權、沒有指令碼許可權的人修改已有資料集的非指令碼欄位後測試預覽，提交的指令碼和庫裡一致時放行
        // （執行的是有指令碼許可權的人儲存過的指令碼；儲存時 updateDataSet 同樣要求指令碼不變）
        if (containsScript(testReqVO.getParams(), testReqVO.getTransforms()) && !hasScriptPermission()) {
            if (testReqVO.getId() == null
                    || !securityFrameworkService.hasPermission(PermissionConstants.AJ_DATA_SET_UPDATE)) {
                throw exception(AJ_DATA_SET_SCRIPT_FORBIDDEN);
            }
            AjDataSetDO dataSet = validateDataSetExists(testReqVO.getId());
            validateScriptUnchanged(dataSet.getCode(), testReqVO.getParams(), testReqVO.getTransforms());
        }
        // 1.2 驗證內容、轉換階段
        validateContent(testReqVO.getType(), testReqVO.getQuery());
        validateTransformStages(testReqVO.getTransforms());

        // 2. 測試取數：關係型資料來源另帶回結果集的列名（後置轉換之前的列），查詢 0 行時前端據此儲存只含欄位名的結果樣例，
        // 設計器仍能列出欄位（上游跟進 UP-35）；資料行不補任何內容
        List<String> columns = new ArrayList<>();
        PageResult<JSONObject> result = execute(null, null, testReqVO.getType(), testReqVO.getSourceCode(), testReqVO.getQuery(),
                testReqVO.getParams(), testReqVO.getTransforms(), null, true, false, columns);
        return new AjDataSetTestRespVO().setList(result.getList()).setTotal(result.getTotal())
                .setColumns(columns.isEmpty() ? null : columns);
    }

    @Override
    public Object verifyDataSetParam(AjDataSetParamVerifyReqVO verifyReqVO) {
        AjDataSetSaveReqVO.Param param = BeanUtils.toBean(verifyReqVO, AjDataSetSaveReqVO.Param.class);
        AjScriptExecutor.VerificationParam verificationParam = buildVerificationParam(verifyReqVO.getSetCode(), param);
        return scriptExecutor.validateParam(param.getValidationScript(), verificationParam);
    }

    @Override
    public PageResult<JSONObject> getDataSetDataPage(String setCode, Map<String, Object> contextData) {
        return getDataSetDataPage(setCode, contextData, false);
    }

    @Override
    public PageResult<JSONObject> getDataSetDataPageWithTotal(String setCode, Map<String, Object> contextData) {
        return getDataSetDataPage(setCode, contextData, true);
    }

    /**
     * 按資料集編碼取數
     *
     * @param totalRequired 是否要求分頁且有真實總數，見 {@link #getDataSetDataPageWithTotal(String, Map)}
     */
    private PageResult<JSONObject> getDataSetDataPage(String setCode, Map<String, Object> contextData, boolean totalRequired) {
        if (StrUtil.isBlank(setCode)) {
            return PageResult.empty();
        }
        // 1. 驗證資料集存在：同源，按編碼取，不檢查資料集的狀態
        AjDataSetDO dataSet = dataSetMapper.selectByCode(setCode);
        if (dataSet == null) {
            throw exception(AJ_DATA_SET_NOT_EXISTS);
        }

        // 2. 取數
        List<AjDataSetSaveReqVO.Param> params = BeanUtils.toBean(dataSetParamMapper.selectListBySetCode(setCode), AjDataSetSaveReqVO.Param.class);
        List<AjDataSetSaveReqVO.Transform> transforms = BeanUtils.toBean(dataSetTransformMapper.selectListBySetCode(setCode), AjDataSetSaveReqVO.Transform.class);
        // 複製一份：引數驗證會改寫引數值（JS 返回替換值），不改動呼叫方傳入的 Map；
        // 呼叫方沒傳引數時按空引數處理（同源 contextData.getOrDefault(引數名, "")），JS 驗證返回的替換值才能用於引數替換
        Map<String, Object> context = contextData == null ? new LinkedHashMap<>() : new LinkedHashMap<>(contextData);
        // 匿名分享、登入但沒有設計許可權的看表取數，只接受資料集宣告的引數和分頁引數，見 filterShareContext
        if (AjShareSecurityUtils.isDeclaredParamsOnly()) {
            filterShareContext(context, params);
        }
        return execute(setCode, dataSet, dataSet.getType(), dataSet.getSourceCode(), dataSet.getQuery(), params, transforms,
                context, false, totalRequired, null);
    }

    /**
     * 匿名分享取數的引數範圍（上游跟進 UP-01）：只保留資料集已儲存的引數（引數名完全相同）和分頁引數 pageNo、pageSize，
     * 其餘請求引數丟棄，不進入前置處理、引數驗證和 SQL 繫結；SQL 裡寫了、但沒有宣告為資料集引數的 ${變數} 按預設（null）繫結。
     * 聯動、查詢條件、表格翻頁傳的都是目標資料集宣告的引數或分頁引數，不受影響。
     * 這裡只限定「哪些引數可以由匿名訪問者傳入」，引數值仍按 {@link AjSqlTemplate} 只作為繫結值；登入使用者變數照舊由服務端寫入
     *
     * @param context 請求引數（已複製），原地移除其餘引數
     * @param params  資料集已儲存的引數
     */
    private static void filterShareContext(Map<String, Object> context, List<AjDataSetSaveReqVO.Param> params) {
        Set<String> allowNames = convertSet(params, AjDataSetSaveReqVO.Param::getName);
        allowNames.add(AjDataSourceQuery.PAGE_NO);
        allowNames.add(AjDataSourceQuery.PAGE_SIZE);
        context.keySet().retainAll(allowNames);
    }

    /**
     * 取數流程，同源：引數驗證 → 引數替換 → 按資料來源型別執行 → 資料轉換；正式取數、測試預覽共用。
     * 在源的基礎上增加（參考 AJ-Report Pro）：引數驗證前執行前置處理；關係型資料來源寫入登入使用者變數
     *
     * @param setCode     資料集編碼，傳給 JS 引數驗證；測試預覽時為 null
     * @param dataSet     已儲存的資料集，結果快取用（版本號、快取時長）；測試預覽時為 null，不走快取
     * @param transforms  資料轉換，已按執行順序排列；按執行階段分為前置處理、後置轉換
     * @param preview     是否測試預覽：引數值取示例值（同源 testTransform），不使用呼叫方傳入的引數
     * @param contextData 查詢引數；preview 為 true 時忽略
     * @param totalRequired 是否要求分頁且有真實總數，見 {@link #getDataSetDataPageWithTotal(String, Map)}
     * @param columns     不為 null 時，關係型資料來源寫入結果集的列名，見 {@link AjDataSourceQuery#getColumns()}
     */
    private PageResult<JSONObject> execute(String setCode, AjDataSetDO dataSet, String setType, String sourceCode, String query,
                                           List<AjDataSetSaveReqVO.Param> params, List<AjDataSetSaveReqVO.Transform> transforms,
                                           Map<String, Object> contextData, boolean preview, boolean totalRequired,
                                           List<String> columns) {
        validateSetType(StrUtil.blankToDefault(setType, AjDataSetTypeEnum.SQL.getType()));
        // 1.1 資料來源：HTTP 資料集不需要資料來源，其餘按資料來源型別執行
        boolean http = AjDataSetTypeEnum.HTTP.getType().equals(setType);
        AjDataSourceDO dataSource = http ? null : dataSourceService.getRequiredDataSourceByCode(sourceCode);
        AjDataSourceTypeEnum type = http ? null : AjDataSourceTypeEnum.of(dataSource.getType());
        if (!http && type == null) {
            throw exception(AJ_DATA_SOURCE_TYPE_NOT_SUPPORTED, dataSource.getType());
        }
        // 1.1.1 要求真實總數時：HTTP 資料集、HTTP 資料來源不支援分頁；Elasticsearch SQL 分頁時 total 恆為 0，同樣不支援
        if (totalRequired && (http || type.isHttp())) {
            throw exception(AJ_DATA_SET_PAGE_NOT_SUPPORTED, http ? AjDataSetTypeEnum.HTTP.getType() : type.getType());
        }
        // 1.2 查詢引數：預覽時沒有呼叫方引數，取示例值。登入使用者變數只用於關係型資料來源的 SQL 繫結，以服務端為準，
        // 覆蓋請求裡同名的引數；HTTP、Elasticsearch SQL 的請求發往配置的外部服務，不寫入登入身份，同名引數照舊按請求引數替換
        Map<String, Object> loginParams = type != null && type.isJdbc() ? buildLoginParams() : Collections.emptyMap();
        Map<String, Object> context = new LinkedHashMap<>(preview ? buildSampleContext(params) : contextData);
        context.putAll(loginParams);
        // 1.3 結果快取（AF.07）：命中時直接返回；資料集、資料來源已按目前租戶查到，授權已由呼叫方完成，
        // 鍵裡帶登入身份，生效範圍見 buildResultCacheKey。不滿足時 cacheKey 為 null，照常取數
        int cacheTtl = preview || dataSet == null ? 0 : dataSetResultCache.getTtlSeconds(dataSet.getCacheTime());
        String cacheKey = cacheTtl > 0 ? buildResultCacheKey(dataSet, dataSource, type, params, transforms,
                loginParams, context, totalRequired) : null;
        if (cacheKey != null) {
            // 查快取前先做取數同樣的可用性驗證：宿主字典停用了資料來源型別時，已快取的結果同樣不返回（同 dataSourceService.query）
            dataSourceService.validateDataSourceQueryable(dataSource);
            PageResult<JSONObject> cached = dataSetResultCache.get(cacheKey);
            if (cached != null) {
                log.debug("[execute][資料集({}) 結果快取命中]", setCode);
                return cached;
            }
        }
        // 1.4 前置處理：按排序執行，改寫查詢引數
        context = transformBefore(filterList(transforms, transform -> AjDataSetTransformStageEnum.isBefore(transform.getStage())), context, loginParams);
        // 1.5 驗證引數（JS 驗證規則）。另記下驗證前的原始值，SQL 片段裡的佔位符使用；
        // 登入使用者變數不會成為 SQL 片段，也不採用驗證指令碼的替換值
        Map<String, Object> rawContext = new HashMap<>(context);
        Set<String> fragmentNames = verifyParams(setCode, params, context, preview);
        fragmentNames.removeAll(LOGIN_PARAM_NAMES);
        context.putAll(loginParams);

        // 2. 引數替換並執行：按資料來源型別交給對應的執行器，引數繫結、分頁、結果解析見各執行器
        AjDataSourceQuery dataSourceQuery = new AjDataSourceQuery().setQuery(query).setParams(context)
                .setRawParams(rawContext).setFragmentNames(fragmentNames).setServerParamNames(LOGIN_PARAM_NAMES)
                .setColumns(columns);
        // 要求真實總數時必須分頁：前置處理之後 pageNo、pageSize 仍須同時存在，否則執行器按全部資料返回、total 為 0
        if (totalRequired && !dataSourceQuery.containsPage()) {
            throw exception(AJ_DATA_SET_PAGE_INVALID, AjDataSourceQuery.PAGE_NO + "、" + AjDataSourceQuery.PAGE_SIZE + " 必填");
        }
        PageResult<JSONObject> result;
        if (http) {
            // HTTP 資料集不需要資料來源：請求資訊在 query 的 JSON 裡（同源：把請求資訊塞進資料來源設定，請求體取其中的 body）
            JSONObject config = parseHttpDataSetConfig(query);
            dataSourceQuery.setQuery(StrUtil.blankToDefault(AjHttpRequestConfig.of(config).getBody(), "{}"));
            result = dataSourceService.query(AjDataSourceTypeEnum.HTTP, config, dataSourceQuery);
        } else {
            result = dataSourceService.query(dataSource, dataSourceQuery);
        }

        // 3. 資料轉換（後置）
        List<AjDataSetSaveReqVO.Transform> afterTransforms = filterList(transforms,
                transform -> !AjDataSetTransformStageEnum.isBefore(transform.getStage()));
        result.setList(transform(afterTransforms, result.getList()));
        // 4. 寫入結果快取
        if (cacheKey != null) {
            dataSetResultCache.put(cacheKey, dataSet.getId(), dataSource.getId(), cacheTtl, result);
        }
        return result;
    }

    /**
     * 結果快取的鍵（AF.07）：不滿足生效範圍時為 null，不走快取。
     *
     * 生效範圍：已儲存的 SQL 資料集，經關係型資料來源取數，由管理後台的真實登入使用者發起（大屏設計與預覽、Excel 預覽與匯出等後台取數）。
     * 以下一律繞過（照常取數、不寫入）：
     * 1. 測試預覽：配置未儲存，沒有版本基線
     * 2. 匿名分享（大屏、Excel、Word 分享取數）：分享按權杖授權、沒有登入身份，暫不快取，不把分享訪問當成某個登入使用者；
     *    沒有登入使用者、登入使用者不是管理後台使用者時同樣繞過
     * 3. 含 JS、Groovy 的資料集（前置處理、後置轉換、引數驗證規則任一含指令碼）：指令碼的輸出可能取決於指令碼外部的狀態，
     *    快取後無法判斷是否仍然成立；dict 轉換隻依賴儲存的配置，可以快取
     * 4. HTTP 資料集、HTTP 類、MongoDB、Redis 資料來源：先只覆蓋關係型資料來源
     *
     * 鍵是以下內容的 SHA-256，任一不同即不同的鍵：
     * 1. 目前租戶（及是否忽略租戶）
     * 2. 資料集編號、編碼、版本號、快取時長，以及查詢、資料來源編碼、引數、轉換的內容（修改資料集會遞增版本號，內容摘要再兜底）
     * 3. 資料來源編號、版本號、型別、連線配置（修改資料來源會遞增版本號）
     * 4. 登入身份：使用者型別、編號、所屬租戶，以及服務端寫入的全部登入使用者變數（帳號、暱稱、角色標識）；角色變化即不同的鍵
     * 5. 本次請求引數（已按匿名分享規則過濾、含分頁引數 pageNo、pageSize），以及是否要求總數
     *
     * @return 鍵；不走快取時為 null
     */
    private String buildResultCacheKey(AjDataSetDO dataSet, AjDataSourceDO dataSource, AjDataSourceTypeEnum type,
                                       List<AjDataSetSaveReqVO.Param> params, List<AjDataSetSaveReqVO.Transform> transforms,
                                       Map<String, Object> loginParams, Map<String, Object> context, boolean totalRequired) {
        // 1. 生效範圍
        if (dataSource == null || type == null || !type.isJdbc() || AjShareSecurityUtils.isShareExecution()
                || containsScript(params, transforms)) {
            return null;
        }
        LoginUser loginUser = SecurityFrameworkUtils.getLoginUser();
        if (loginUser == null || ObjUtil.notEqual(loginUser.getUserType(), UserTypeEnum.ADMIN.getValue())) {
            return null;
        }
        // 2. 計算鍵：各部分按「長度:內容」拼接，見 buildSignatureEntry
        try {
            String text = buildSignatureEntry("ajds-v1",
                    String.valueOf(TenantContextHolder.getTenantId()), String.valueOf(TenantContextHolder.isIgnore()),
                    String.valueOf(dataSet.getId()), dataSet.getCode(), String.valueOf(dataSet.getVersion()),
                    String.valueOf(dataSet.getCacheTime()),
                    dataSet.getType(), dataSet.getSourceCode(), dataSet.getQuery(),
                    CACHE_KEY_MAPPER.writeValueAsString(convertList(params, param -> Arrays.asList(param.getName(),
                            param.getType(), param.getRequired(), param.getSampleValue(), param.getValidationScript()))),
                    CACHE_KEY_MAPPER.writeValueAsString(convertList(transforms, transform -> Arrays.asList(transform.getType(),
                            transform.getTransformScript(), normalizeStage(transform.getStage())))),
                    String.valueOf(dataSource.getId()), String.valueOf(dataSource.getVersion()), dataSource.getType(),
                    dataSource.getConfig(),
                    String.valueOf(loginUser.getUserType()), String.valueOf(loginUser.getId()),
                    String.valueOf(loginUser.getTenantId()), CACHE_KEY_MAPPER.writeValueAsString(loginParams),
                    CACHE_KEY_MAPPER.writeValueAsString(context), String.valueOf(totalRequired));
            return DigestUtil.sha256Hex(text);
        } catch (RuntimeException ex) { // 引數裡有無法序列化的值：不走快取
            log.warn("[buildResultCacheKey][資料集({}) 無法計算結果快取的鍵，不走快取：{}]", dataSet.getCode(), ex.getMessage());
            return null;
        }
    }

    /**
     * 前置處理：按順序執行 js、javaBean 指令碼，每一步的輸入是上一步改寫後的查詢引數，見 {@link AjScriptExecutor#transformParams}。
     * 每一步之後重新寫入登入使用者變數，指令碼不能改寫；指令碼為空的跳過（同後置轉換）。
     * 改寫後的引數照常經過引數驗證和 SQL 繫結：引數值仍只是繫結值，SQL 片段仍只來自宣告為 sql 的引數的驗證指令碼
     *
     * @param transforms  前置處理，已按執行順序排列
     * @param context     查詢引數，已寫入登入使用者變數
     * @param loginParams 登入使用者變數
     * @return 改寫後的查詢引數
     */
    private Map<String, Object> transformBefore(List<AjDataSetSaveReqVO.Transform> transforms, Map<String, Object> context,
                                                Map<String, Object> loginParams) {
        Map<String, Object> result = context;
        for (AjDataSetSaveReqVO.Transform transform : transforms) {
            // 庫裡的資料可能繞過了儲存時的驗證：型別不是指令碼的，同儲存時一樣報錯
            AjDataSetTransformTypeEnum type = AjDataSetTransformTypeEnum.of(transform.getType());
            if (type == null || !type.isScript()) {
                throw exception(AJ_DATA_SET_TRANSFORM_STAGE_INVALID, "前置處理只支援 js、javaBean 指令碼");
            }
            if (StrUtil.isBlank(transform.getTransformScript())) {
                continue;
            }
            result = new LinkedHashMap<>(scriptExecutor.transformParams(type == AjDataSetTransformTypeEnum.GROOVY,
                    transform.getTransformScript(), result));
            result.putAll(loginParams);
        }
        return result;
    }

    /**
     * 登入使用者變數：目前管理後台登入使用者的編號、帳號、暱稱、已開啟角色的角色標識，複用宿主的使用者、角色服務（角色走快取）。
     * 參考 AJ-Report Pro 的 ajReportUserId、ajReportUsername、ajReportNickName、ajReportRoles，按芋道的命名改為 login 字首；
     * 角色取穩定、可查詢的 system_role.code 列表，不帶角色物件。登入使用者變數是 {@link AjSqlTemplate} 的服務端引數，
     * 引號外原樣繫結：角色標識 001、1 都是字串，不按數字串轉換。只寫入關係型資料來源的取數：HTTP 資料集、HTTP、
     * Elasticsearch SQL 資料來源的請求發往配置的外部服務，不帶登入身份，見 {@link #execute}
     *
     * 匿名分享（見 {@link AjShareSecurityUtils#executeAsShare}）、沒有登入使用者、登入使用者不是管理後台使用者時：
     * 編號、帳號、暱稱為 null，角色為空列表。按 {@link AjSqlTemplate} 的規則，引號外的 ${loginUserId} 為 NULL、
     * in (${loginRoleCodes}) 為 in (NULL)；只由登入使用者變陣列成的 '${loginUsername}' 也寫成 NULL，
     * 比較都不成立，查不到資料；與其他文字寫在同一個引號裡時（如 '%${loginUsername}%'）同其他引數，拼入文字 "null"
     *
     * @return 引數名 → 值，各個值不可修改
     */
    private Map<String, Object> buildLoginParams() {
        // 1. 預設按匿名：沒有登入使用者
        Map<String, Object> params = new LinkedHashMap<>();
        params.put(LOGIN_USER_ID, null);
        params.put(LOGIN_USERNAME, null);
        params.put(LOGIN_NICKNAME, null);
        params.put(LOGIN_ROLE_CODES, Collections.emptyList());
        // 2. 匿名分享不採用請求裡碰巧帶著的宿主登入身份；只認管理後台使用者
        LoginUser loginUser = AjShareSecurityUtils.isShareExecution() ? null : SecurityFrameworkUtils.getLoginUser();
        if (loginUser != null && ObjUtil.equal(loginUser.getUserType(), UserTypeEnum.ADMIN.getValue())) {
            // 3. 使用者資訊、角色標識：角色只取開啟的，按標識排序，結果穩定
            params.put(LOGIN_USER_ID, loginUser.getId());
            AdminUserRespDTO user = adminUserApi.getUser(loginUser.getId());
            if (user != null) {
                params.put(LOGIN_USERNAME, user.getUsername());
                params.put(LOGIN_NICKNAME, user.getNickname());
            }
            Set<String> roleCodeSet = permissionApi.getEnabledUserRoleCodeList(loginUser.getId());
            if (CollUtil.isNotEmpty(roleCodeSet)) {
                List<String> roleCodes = filterList(roleCodeSet, StrUtil::isNotBlank);
                Collections.sort(roleCodes);
                params.put(LOGIN_ROLE_CODES, Collections.unmodifiableList(roleCodes));
            }
        }
        return params;
    }

    /**
     * 預覽用的引數：引數名 → 示例值
     */
    private static Map<String, Object> buildSampleContext(List<AjDataSetSaveReqVO.Param> params) {
        Map<String, Object> context = new HashMap<>();
        if (params != null) {
            params.forEach(param -> context.put(param.getName(), param.getSampleValue()));
        }
        return context;
    }

    /**
     * 引數驗證，同源 DataSetParamServiceImpl#verification：
     * 1. contextData 不為 null：引數值取 contextData（預設為空串）寫入示例值。測試預覽預設時保持 null：
     *    同源 testTransform 直接驗證示例項，區分 null 與空串；引數值取 contextData，前置處理改寫後的值同樣驗證
     * 2. 只有驗證規則非空的引數會呼叫 JS 驗證，指令碼的入參是完整的引數物件（同源 DataSetParamDto）；
     *    返回 false 驗證不透過；返回字串則替換引數值（寫回 contextData 和示例值）
     * 3. 源對返回 null 會拋空指標，這裡按驗證不透過處理
     *
     * @param preview 是否測試預覽
     * @return SQL 片段引數的引數名：型別宣告為 sql、且引數值被驗證指令碼的返回值替換，見 {@link AjSqlTemplate}
     */
    private Set<String> verifyParams(String setCode, List<AjDataSetSaveReqVO.Param> params, Map<String, Object> contextData,
                                     boolean preview) {
        Set<String> fragmentNames = new HashSet<>();
        if (CollUtil.isEmpty(params)) {
            return fragmentNames;
        }
        for (AjDataSetSaveReqVO.Param param : params) {
            // 1. 引數值取查詢引數（已經過前置處理）：正式取數預設為空串；預覽預設保持 null
            if (contextData != null) {
                Object value = contextData.get(param.getName());
                param.setSampleValue(value != null ? value.toString() : preview ? null : "");
            }
            // 2. 沒有驗證規則的引數不驗證
            if (StrUtil.isBlank(param.getValidationScript())) {
                continue;
            }
            // 3. 執行 JS 驗證：false、null 不透過；其他返回值作為替換後的引數值
            Object verification = scriptExecutor.validateParam(param.getValidationScript(), buildVerificationParam(setCode, param));
            if (verification instanceof Boolean) {
                if (!(Boolean) verification) {
                    throw exception(AJ_DATA_SET_PARAM_VERIFY_FAILED);
                }
            } else if (verification == null) {
                throw exception(AJ_DATA_SET_PARAM_VERIFY_FAILED);
            } else {
                if (contextData != null) {
                    contextData.put(param.getName(), verification);
                }
                param.setSampleValue(verification.toString());
                if (isSqlFragmentType(param.getType())) {
                    fragmentNames.add(param.getName());
                }
            }
        }
        return fragmentNames;
    }

    /**
     * 資料轉換，同源 DataSetTransformServiceImpl#transform：按順序依次執行；js、javaBean 交給 {@link AjScriptExecutor}，dict 本地對映
     *
     * @param transforms 轉換，已按執行順序排列
     * @param data       資料行，可為 null（按空資料處理）
     * @return 轉換後的資料行
     */
    private List<JSONObject> transform(List<AjDataSetSaveReqVO.Transform> transforms, List<JSONObject> data) {
        List<JSONObject> rows = data == null ? new ArrayList<>() : data;
        if (CollUtil.isEmpty(transforms)) {
            return rows;
        }
        for (AjDataSetSaveReqVO.Transform transform : transforms) {
            // 1. 驗證轉換型別：庫裡已存的型別可能不在列舉內
            AjDataSetTransformTypeEnum type = AjDataSetTransformTypeEnum.of(transform.getType());
            if (type == null) {
                throw exception(AJ_DATA_SET_TRANSFORM_TYPE_NOT_SUPPORTED, transform.getType());
            }
            // 2. 按型別執行；指令碼為空的 js、javaBean 跳過，同源
            String transformScript = transform.getTransformScript();
            switch (type) {
                case DICT:
                    rows = transformDict(transformScript, rows);
                    break;
                case JS:
                    if (StrUtil.isNotBlank(transformScript)) {
                        rows = scriptExecutor.transformJs(transformScript, rows);
                    }
                    break;
                case GROOVY:
                    if (StrUtil.isNotBlank(transformScript)) {
                        rows = scriptExecutor.transformGroovy(transformScript, rows);
                        // AjGroovyHandler 可以顯式返回 null：同入參為 null，按空資料處理，避免後續轉換（如 dict）空指標（源會空指標）
                        if (rows == null) {
                            rows = new ArrayList<>();
                        }
                    }
                    break;
            }
        }
        return rows;
    }

    /**
     * 字典轉換，同源 DictTransformServiceImpl：轉換指令碼是 {欄位: {鍵: 顯示值}} 的 JSON，
     * 行裡該欄位的值（toString）命中鍵就替換為顯示值；未命中、顯示值為空白、欄位值為 null 的保持原樣。
     * 對映直接來自轉換配置，不依賴宿主字典表。
     * 同源：儲存時不驗證配置格式；執行時整體不是 JSON 物件、或行裡出現的欄位對應的對映不是物件，按配置錯誤丟擲
     * （源拋未處理的異常）；欄位值為 null、資料行為 null（JS、Groovy 轉換可能返回）時跳過（源會空指標）
     */
    static List<JSONObject> transformDict(String dictConfig, List<JSONObject> data) {
        if (StrUtil.isBlank(dictConfig) || data == null) {
            return data;
        }
        // 1. 解析字典對映
        JSONObject mapping = parseDictConfig(dictConfig);
        // 2. 逐行逐欄位翻譯：只處理對映裡有的欄位
        for (JSONObject row : data) {
            if (row == null) {
                continue;
            }
            for (String key : new ArrayList<>(row.keySet())) {
                if (!mapping.containsKey(key)) {
                    continue;
                }
                JSONObject dict = getDictMapping(mapping, key);
                Object value = row.get(key);
                if (dict == null || value == null) {
                    continue;
                }
                String display = dict.getString(value.toString());
                if (StrUtil.isNotBlank(display)) {
                    row.put(key, display);
                }
            }
        }
        return data;
    }

    /**
     * 解析字典轉換配置：JSON 物件；空白表示不轉換。欄位的對映在用到時才解析，同源
     *
     * @param dictConfig 字典轉換配置 {欄位: {鍵: 顯示值}}
     * @return 欄位 → 對映
     */
    static JSONObject parseDictConfig(String dictConfig) {
        if (StrUtil.isBlank(dictConfig)) {
            return new JSONObject();
        }
        // 同源用 fastjson 解析：值可以是物件，也可以是物件的 JSON 文字，見 getDictMapping
        JSONObject mapping;
        try {
            mapping = JSON.parseObject(dictConfig, JSONReader.Feature.AllowUnQuotedFieldNames);
        } catch (JSONException | ClassCastException ex) {
            throw exception(AJ_DATA_SET_DICT_INVALID, "不是合法的 JSON 物件");
        }
        if (mapping == null) {
            throw exception(AJ_DATA_SET_DICT_INVALID, "不是合法的 JSON 物件");
        }
        return mapping;
    }

    /**
     * 取欄位的字典對映，同源 jsonObject.getJSONObject(key)：值是物件或物件的 JSON 文字時可用，否則按配置錯誤丟擲。
     * 值是 JSON 文字時同 fastjson 1.x API 的寬鬆解析，如 "{active:'啟用'}"；Fastjson2 的 getJSONObject 不允許不帶引號的鍵。
     * 同 1.x API：空串、不分大小寫的 "null" 視為沒有對映
     */
    private static JSONObject getDictMapping(JSONObject mapping, String key) {
        try {
            Object value = mapping.get(key);
            if (value instanceof String) {
                String text = (String) value;
                if (text.isEmpty() || "null".equalsIgnoreCase(text)) {
                    return null;
                }
                return JSON.parseObject(text, JSONReader.Feature.AllowUnQuotedFieldNames);
            }
            return mapping.getJSONObject(key);
        } catch (RuntimeException ex) {
            throw exception(AJ_DATA_SET_DICT_INVALID, "欄位 " + key + " 的對映必須是 {鍵: 顯示值} 物件");
        }
    }

    /**
     * 構建 JS 引數驗證的入參：欄位名同源 DataSetParamDto（sampleItem、paramName 等），原版驗證指令碼可以直接用
     */
    private static AjScriptExecutor.VerificationParam buildVerificationParam(String setCode, AjDataSetSaveReqVO.Param param) {
        return new AjScriptExecutor.VerificationParam().setSetCode(setCode)
                .setParamName(param.getName()).setParamDesc(param.getDescription()).setParamType(param.getType())
                .setSampleItem(param.getSampleValue())
                .setRequiredFlag(param.getRequired() == null ? null : (param.getRequired() ? 1 : 0))
                .setValidationRules(param.getValidationScript()).setOrderNum(param.getSort());
    }

    @Override
    public List<AjDataSetDefinitionBO> exportDataSetDefinitionList(Collection<String> setCodes) {
        List<AjDataSetDefinitionBO> definitions = new ArrayList<>();
        if (CollUtil.isEmpty(setCodes)) {
            return definitions;
        }
        for (String setCode : new LinkedHashSet<>(setCodes)) {
            AjDataSetDO dataSet = StrUtil.isBlank(setCode) ? null : dataSetMapper.selectByCode(setCode);
            if (dataSet == null) { // 不存在的編碼跳過
                continue;
            }
            definitions.add(BeanUtils.toBean(dataSet, AjDataSetDefinitionBO.class)
                    .setDataSetParams(BeanUtils.toBean(dataSetParamMapper.selectListBySetCode(dataSet.getCode()),
                            AjDataSetDefinitionBO.Param.class))
                    .setDataSetTransforms(BeanUtils.toBean(dataSetTransformMapper.selectListBySetCode(dataSet.getCode()),
                            AjDataSetDefinitionBO.Transform.class)));
        }
        return definitions;
    }

    @Override
    public List<AjDataSetDefinitionBO> exportDataSetList(Collection<Long> ids) {
        // 按編號查出目前租戶的資料集（租戶外掛過濾），按編碼匯出完整定義；不存在的編號跳過
        List<AjDataSetDO> dataSets = CollUtil.isEmpty(ids) ? Collections.emptyList() : dataSetMapper.selectByIds(ids);
        return exportDataSetDefinitionList(convertList(dataSets, AjDataSetDO::getCode));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AjDataSetImportRespVO importDataSetList(byte[] content) {
        // 1.1 解析：同大屏 ZIP 裡的 dataset.json，嚴格按資料集定義繫結
        List<AjDataSetDefinitionBO> definitions = parseDataSetDefinitions(content);
        if (CollUtil.isEmpty(definitions)) {
            throw exception(AJ_DATA_SET_DEFINITION_INVALID, "檔案裡沒有資料集");
        }
        // 1.2 含指令碼時驗證指令碼許可權：同大屏匯入，在任何寫入之前；定義不合法時在這裡丟擲
        if (containsDataSetDefinitionScript(definitions)) {
            requireScriptPermission();
        }

        // 2. 匯入：已存在同編碼的跳過（同 AJ-Report）；任一定義不合法、引用的資料來源不存在時整批迴滾
        List<String> createCodes = importDataSetDefinitionList0(definitions);
        List<String> existCodes = new ArrayList<>(new LinkedHashSet<>(convertList(definitions, AjDataSetDefinitionBO::getCode)));
        existCodes.removeAll(createCodes);
        return new AjDataSetImportRespVO().setCreateCodes(createCodes).setExistCodes(existCodes);
    }

    /**
     * 解析資料集定義檔案：同大屏匯入的 dataset.json 讀取器，文字逐字保留、型別嚴格；不是 JSON 陣列等格式錯誤整體拒絕
     */
    private static List<AjDataSetDefinitionBO> parseDataSetDefinitions(byte[] content) {
        try {
            return AjDataSetDefinitionUtils.parseDataSetDefinitions(content);
        } catch (IOException ex) {
            throw exception(AJ_DATA_SET_DEFINITION_INVALID, "檔案不是合法的資料集定義 JSON");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void importDataSetDefinitionList(List<AjDataSetDefinitionBO> definitions) {
        importDataSetDefinitionList0(definitions);
    }

    /**
     * 匯入資料集定義：大屏匯入、資料集管理的獨立匯入共用；許可權由呼叫方負責
     *
     * @return 新建的資料集編碼，按定義的順序
     */
    private List<String> importDataSetDefinitionList0(List<AjDataSetDefinitionBO> definitions) {
        if (CollUtil.isEmpty(definitions)) {
            return Collections.emptyList();
        }
        // 1. 解析定義並驗證：任一定義不合法時整體失敗，不會匯入一半
        List<AjDataSetSaveReqVO> reqVOs = buildDataSetSaveReqVOList(definitions);

        // 2. 批次查出已存在的編碼；同 AJ-Report：已存在同編碼的資料集跳過，同一批裡重複的編碼只匯入第一個
        Set<String> existsCodes = convertSet(dataSetMapper.selectListByCodes(
                convertSet(reqVOs, AjDataSetSaveReqVO::getCode)), AjDataSetDO::getCode);
        List<AjDataSetSaveReqVO> createReqVOs = convertList(reqVOs, Function.identity(),
                reqVO -> existsCodes.add(reqVO.getCode())); // 按原順序，add 成功（不存在、批內首次出現）的才新建

        // 3. 驗證要新建的 SQL 資料集引用的資料來源存在：同頁面新增，只查目前租戶的資料來源；跳過的資料集不驗證
        createReqVOs.forEach(reqVO -> validateDataSourceReference(reqVO.getType(), reqVO.getSourceCode()));

        // 4. 新增資料集
        createReqVOs.forEach(reqVO -> createDataSet0(reqVO, false)); // 許可權由呼叫方負責
        return convertList(createReqVOs, AjDataSetSaveReqVO::getCode);
    }

    @Override
    public boolean containsDataSetDefinitionScript(List<AjDataSetDefinitionBO> definitions) {
        // 與匯入走同一套轉換、驗證：定義不合法時丟擲，不當成「不含指令碼」放行；呼叫方據此在任何寫入之前攔下
        List<AjDataSetSaveReqVO> reqVOs = buildDataSetSaveReqVOList(definitions);
        return anyMatch(reqVOs, reqVO -> containsScript(reqVO.getParams(), reqVO.getTransforms()));
    }

    /**
     * 構建資料集儲存請求列表：逐個轉換、驗證資料集定義，再驗證內容（HTTP 資料集的請求資訊）；任一不合法時丟擲
     */
    private List<AjDataSetSaveReqVO> buildDataSetSaveReqVOList(List<AjDataSetDefinitionBO> definitions) {
        List<AjDataSetSaveReqVO> reqVOs = convertList(definitions, AjDataSetServiceImpl::buildDataSetSaveReqVO);
        reqVOs.forEach(reqVO -> {
            validateContent(reqVO.getType(), reqVO.getQuery());
            validateTransformStages(reqVO.getTransforms());
        });
        return reqVOs;
    }

    /**
     * 構建資料集儲存請求：由匯入的定義轉換；匯入的內容與頁面儲存一樣，經過同一套長度、型別驗證。
     * 編號、版本號、審計欄位不在定義裡，不會被採用。
     * 引數、轉換先按 sort 升序排列（空值排最後，同值保持原順序），儲存時再按此順序從 1 重新編號
     */
    private static AjDataSetSaveReqVO buildDataSetSaveReqVO(AjDataSetDefinitionBO definition) {
        // 1. 欄位同名直接複製：定義、引數、轉換不能是 null 元素；引數、轉換預設（null）時 convertList 得到空列表
        AjDataSetSaveReqVO reqVO = BeanUtils.toBean(validateDefinitionElement(definition), AjDataSetSaveReqVO.class)
                .setParams(convertList(definition.getDataSetParams(),
                        param -> BeanUtils.toBean(validateDefinitionElement(param), AjDataSetSaveReqVO.Param.class)))
                .setTransforms(convertList(definition.getDataSetTransforms(),
                        transform -> BeanUtils.toBean(validateDefinitionElement(transform), AjDataSetSaveReqVO.Transform.class)));
        if (reqVO.getStatus() == null) {
            reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus());
        }

        // 2. 引數、轉換排序
        reqVO.getParams().sort(Comparator.comparing(AjDataSetSaveReqVO.Param::getSort, Comparator.nullsLast(Comparator.naturalOrder())));
        reqVO.getTransforms().sort(Comparator.comparing(AjDataSetSaveReqVO.Transform::getSort, Comparator.nullsLast(Comparator.naturalOrder())));

        // 3. 驗證：同頁面儲存的長度、型別驗證
        try {
            ValidationUtils.validate(reqVO);
        } catch (ConstraintViolationException ex) {
            throw exception(AJ_DATA_SET_DEFINITION_INVALID,
                    StrUtil.maxLength(ex.getConstraintViolations().iterator().next().getMessage(), 100));
        }
        return reqVO;
    }

    /**
     * 驗證資料集定義裡的元素（定義、引數、轉換）不是 null：dataset.json 裡寫了 null 元素時，整批不匯入
     */
    private static <T> T validateDefinitionElement(T element) {
        if (element == null) {
            throw exception(AJ_DATA_SET_DEFINITION_INVALID, "格式不正確");
        }
        return element;
    }

}
