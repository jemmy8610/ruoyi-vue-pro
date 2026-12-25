package cn.iocoder.yudao.module.report.service.ajreport.datasource;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.common.biz.system.dict.dto.DictDataRespDTO;
import cn.iocoder.yudao.framework.common.core.KeyValue;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.vo.AjDataSourcePageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.vo.AjDataSourceSaveReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.vo.AjDataSourceTestReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.datasource.AjDataSourceMapper;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.core.cache.AjDataSetResultCache;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceExecutor;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceQuery;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.jdbc.AjJdbcManager;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.mongodb.AjMongoExecutor;
import cn.iocoder.yudao.module.system.api.dict.DictDataApi;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONReader;
import com.mzt.logapi.context.LogRecordContext;
import com.mzt.logapi.starter.annotation.LogRecord;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;
import static cn.iocoder.yudao.module.report.enums.DictTypeConstants.AJ_DATA_SOURCE_TYPE;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.enums.LogRecordConstants.*;

/**
 * AJ 資料來源 Service 實現類
 *
 * @author 芋道原始碼
 */
@Service
@Validated
public class AjDataSourceServiceImpl implements AjDataSourceService {

    @Resource
    private AjDataSourceMapper dataSourceMapper;

    /**
     * 資料來源執行器：沒有安裝 MongoDB 驅動 mongodb-driver-sync 時，不含 AjMongoExecutor
     */
    @Resource
    private List<AjDataSourceExecutor> executors;
    /**
     * 資料來源執行器，按 family 索引；由 {@link #init()} 構建
     */
    private final Map<AjDataSourceTypeEnum.Family, AjDataSourceExecutor> executorMap = new EnumMap<>(AjDataSourceTypeEnum.Family.class);
    /**
     * 關係型連線池：修改、刪除資料來源後銷燬
     */
    @Resource
    private AjJdbcManager jdbcManager;
    /**
     * 資料集結果快取：修改、刪除資料來源後釋放引用它的結果
     */
    @Resource
    private AjDataSetResultCache dataSetResultCache;

    @Resource
    private DictDataApi dictDataApi;

    @PostConstruct
    private void init() {
        executors.forEach(executor -> {
            AjDataSourceExecutor oldExecutor = executorMap.put(executor.getFamily(), executor);
            Assert.isNull(oldExecutor, "資料來源執行器({}) 重複", executor.getFamily());
        });
    }

    @Override
    @LogRecord(type = AJ_DATA_SOURCE_TYPE, subType = AJ_DATA_SOURCE_CREATE_SUB_TYPE, bizNo = "{{#dataSource.id}}",
            success = AJ_DATA_SOURCE_CREATE_SUCCESS)
    public Long createDataSource(AjDataSourceSaveReqVO createReqVO) {
        // 1.1 驗證型別可用、編碼唯一
        AjDataSourceTypeEnum type = validateTypeEnabled(validateType(createReqVO.getType()));
        validateCodeUnique(createReqVO.getCode());
        // 1.2 驗證連線配置
        JSONObject config = parseConfig(createReqVO.getConfig());
        validateConfig(type, config);

        // 2. 插入資料來源：忽略請求裡的編號，由資料庫生成（連線池按資料來源編號複用，見 AjJdbcManager）
        AjDataSourceDO dataSource = BeanUtils.toBean(createReqVO, AjDataSourceDO.class)
                .setId(null).setConfig(config.toJSONString()).setVersion(null);
        dataSourceMapper.insert(dataSource);

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("dataSource", dataSource);
        return dataSource.getId();
    }

    @Override
    @LogRecord(type = AJ_DATA_SOURCE_TYPE, subType = AJ_DATA_SOURCE_UPDATE_SUB_TYPE, bizNo = "{{#updateReqVO.id}}",
            success = AJ_DATA_SOURCE_UPDATE_SUCCESS)
    public void updateDataSource(AjDataSourceSaveReqVO updateReqVO) {
        // 1.1 驗證存在、版本號必填；編碼、型別不可修改
        AjDataSourceDO oldDataSource = validateDataSourceExists(updateReqVO.getId());
        if (updateReqVO.getVersion() == null) {
            throw exception(AJ_DATA_SOURCE_VERSION_REQUIRED);
        }
        if (ObjUtil.notEqual(oldDataSource.getCode(), updateReqVO.getCode())
                || ObjUtil.notEqual(oldDataSource.getType(), updateReqVO.getType())) {
            throw exception(AJ_DATA_SOURCE_IMMUTABLE);
        }
        AjDataSourceTypeEnum type = validateTypeEnabled(validateType(oldDataSource.getType()));
        // 1.2 驗證連線配置：口令按提交的值儲存，不沿用已儲存的口令
        JSONObject config = parseConfig(updateReqVO.getConfig());
        validateConfig(type, config);

        // 2.1 更新資料來源：帶樂觀鎖，版本號不一致時不更新
        AjDataSourceDO updateObj = BeanUtils.toBean(updateReqVO, AjDataSourceDO.class)
                .setDescription(StrUtil.nullToEmpty(updateReqVO.getDescription())).setConfig(config.toJSONString());
        if (dataSourceMapper.updateById(updateObj) == 0) {
            throw exception(AJ_DATA_VERSION_CONFLICT);
        }
        // 2.2 銷燬舊連線池；釋放結果快取（版本號已變，舊結果本就取不到，這裡只是提前釋放記憶體）
        jdbcManager.removePool(oldDataSource.getId());
        dataSetResultCache.invalidateDataSource(oldDataSource.getId());

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("dataSource", oldDataSource.setName(updateReqVO.getName()));
    }

    @Override
    @LogRecord(type = AJ_DATA_SOURCE_TYPE, subType = AJ_DATA_SOURCE_DELETE_SUB_TYPE, bizNo = "{{#id}}",
            success = AJ_DATA_SOURCE_DELETE_SUCCESS)
    public void deleteDataSource(Long id) {
        // 1. 驗證存在
        AjDataSourceDO dataSource = validateDataSourceExists(id);

        // 2.1 刪除資料來源（邏輯刪除）
        dataSourceMapper.deleteById(id);
        // 2.2 銷燬連線池、釋放結果快取
        jdbcManager.removePool(id);
        dataSetResultCache.invalidateDataSource(id);

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("dataSource", dataSource);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteDataSourceList(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return;
        }
        ids.forEach(id -> getSelf().deleteDataSource(id));
    }

    private AjDataSourceDO validateDataSourceExists(Long id) {
        AjDataSourceDO dataSource = dataSourceMapper.selectById(id);
        if (dataSource == null) {
            throw exception(AJ_DATA_SOURCE_NOT_EXISTS);
        }
        return dataSource;
    }

    private void validateCodeUnique(String code) {
        if (dataSourceMapper.selectByCode(code) != null) {
            throw exception(AJ_DATA_SOURCE_CODE_DUPLICATE);
        }
    }

    private static AjDataSourceTypeEnum validateType(String value) {
        AjDataSourceTypeEnum type = AjDataSourceTypeEnum.of(value);
        if (type == null) {
            throw exception(AJ_DATA_SOURCE_TYPE_NOT_SUPPORTED, value);
        }
        return type;
    }

    /**
     * 驗證型別在宿主字典裡是否啟用：字典為空或缺少該值，都按未啟用處理
     */
    private AjDataSourceTypeEnum validateTypeEnabled(AjDataSourceTypeEnum type) {
        List<DictDataRespDTO> dictDataList = dictDataApi.getDictDataList(AJ_DATA_SOURCE_TYPE);
        Map<AjDataSourceTypeEnum, String> enabledTypes = buildEnabledTypes(dictDataList);
        if (!enabledTypes.containsKey(type)) {
            throw exception(AJ_DATA_SOURCE_TYPE_DISABLED, type.getType());
        }
        return type;
    }

    @Override
    public List<KeyValue<AjDataSourceTypeEnum, String>> getDataSourceTypeList() {
        List<DictDataRespDTO> dictDataList = dictDataApi.getDictDataList(AJ_DATA_SOURCE_TYPE);
        Map<AjDataSourceTypeEnum, String> enabledTypes = buildEnabledTypes(dictDataList);
        return convertList(enabledTypes.entrySet(), entry -> new KeyValue<>(entry.getKey(), entry.getValue()));
    }

    /**
     * 計算可用的型別及顯示名稱：取字典啟用項，名稱、順序取字典；字典值對應不到列舉的沒有連線表單，忽略
     */
    private static Map<AjDataSourceTypeEnum, String> buildEnabledTypes(List<DictDataRespDTO> dictDataList) {
        Map<AjDataSourceTypeEnum, String> types = new LinkedHashMap<>();
        for (DictDataRespDTO dictData : dictDataList) {
            AjDataSourceTypeEnum type = AjDataSourceTypeEnum.of(dictData.getValue());
            if (type != null && CommonStatusEnum.isEnable(dictData.getStatus())) {
                types.put(type, dictData.getLabel());
            }
        }
        return types;
    }

    @Override
    public AjDataSourceDO getDataSource(Long id) {
        return dataSourceMapper.selectById(id);
    }

    @Override
    public PageResult<AjDataSourceDO> getDataSourcePage(AjDataSourcePageReqVO pageReqVO) {
        return dataSourceMapper.selectPage(pageReqVO);
    }

    @Override
    public List<AjDataSourceDO> getDataSourceList(Integer status, Collection<String> types) {
        if (CollUtil.isEmpty(types)) {
            return Collections.emptyList();
        }
        return dataSourceMapper.selectList(status, types);
    }

    @Override
    public AjDataSourceDO getRequiredDataSourceByCode(String code) {
        AjDataSourceDO dataSource = dataSourceMapper.selectByCode(code);
        if (dataSource == null) {
            throw exception(AJ_DATA_SOURCE_NOT_EXISTS);
        }
        return dataSource;
    }

    @Override
    public void testConnection(AjDataSourceTestReqVO reqVO) {
        // 1.1 驗證型別可用，解析連線配置；同源，只按提交的型別、配置測試，不讀已儲存的資料來源
        AjDataSourceTypeEnum type = validateTypeEnabled(validateType(reqVO.getType()));
        JSONObject config = parseConfig(reqVO.getConfig());
        // 1.2 驗證連線配置：口令按提交的值測試，不讀已儲存的口令
        AjDataSourceExecutor executor = getExecutor(type);
        executor.validateConfig(type, config);

        // 2. 測試連線：關係型建立連線；MongoDB、Redis 連線後 ping；HTTP、Elasticsearch SQL 按配置發一次請求
        executor.testConnection(type, config);
    }

    @Override
    public PageResult<JSONObject> query(AjDataSourceDO dataSource, AjDataSourceQuery query) {
        // 1. 驗證型別：在字典中啟用
        AjDataSourceTypeEnum type = validateDataSourceQueryable(dataSource);

        // 2. 按已儲存的連線配置取數
        JSONObject config = parseStoredConfig(dataSource);
        return getExecutor(type).query(dataSource.getId(), type, config, query);
    }

    @Override
    public AjDataSourceTypeEnum validateDataSourceQueryable(AjDataSourceDO dataSource) {
        return validateTypeEnabled(validateType(dataSource.getType()));
    }

    @Override
    public PageResult<JSONObject> query(AjDataSourceTypeEnum type, JSONObject config, AjDataSourceQuery query) {
        return getExecutor(type).query(null, type, config, query);
    }

    /**
     * 獲得資料來源型別對應的執行器：只有 MongoDB 可能因為沒有安裝驅動而沒有執行器
     */
    private AjDataSourceExecutor getExecutor(AjDataSourceTypeEnum type) {
        AjDataSourceExecutor executor = executorMap.get(type.getFamily());
        if (executor == null) {
            throw exception(AJ_DATA_SOURCE_CONNECTION_FAILED, AjMongoExecutor.DRIVER_MISSING_MESSAGE);
        }
        return executor;
    }

    /**
     * 解析前端提交的連線配置：必須是 JSON 物件；同 fastjson 1.x API 的寬鬆解析，鍵可以不帶引號、可以用單引號
     */
    private static JSONObject parseConfig(String text) {
        JSONObject config = JSON.parseObject(text, JSONReader.Feature.AllowUnQuotedFieldNames);
        if (config == null) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "不能為空");
        }
        return config;
    }

    /**
     * 解析已儲存的連線配置：為空按空物件處理，取數時由必填項報錯
     */
    private static JSONObject parseStoredConfig(AjDataSourceDO dataSource) {
        if (StrUtil.isBlank(dataSource.getConfig())) {
            return new JSONObject();
        }
        JSONObject config = JSON.parseObject(dataSource.getConfig(), JSONReader.Feature.AllowUnQuotedFieldNames);
        return config != null ? config : new JSONObject();
    }

    /**
     * 驗證連線配置：必填項、請求方式、請求頭 JSON；MongoDB 的連線地址、Redis 的埠等格式，規則見各執行器
     */
    private void validateConfig(AjDataSourceTypeEnum type, JSONObject config) {
        getExecutor(type).validateConfig(type, config);
    }

    private AjDataSourceServiceImpl getSelf() {
        return SpringUtil.getBean(getClass());
    }

}
