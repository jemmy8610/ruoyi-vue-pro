package cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource;

import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.apilog.core.annotation.ApiAccessLog;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.vo.*;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import cn.iocoder.yudao.module.report.service.ajreport.datasource.AjDataSourceService;
import tools.jackson.core.type.TypeReference;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_API_URL;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_AUTH;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_BODY;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_CONNECT_URL;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_DATABASE;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_DRIVER_NAME;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_HEADER;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_HOST;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_JDBC_URL;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_METHOD;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_PASSWORD;
import static cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO.CONFIG_KEY_PORT;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.AJ_DATA_SOURCE_CONFIG_INVALID;

@Tag(name = "管理後台 - AJ 資料來源")
@RestController
@RequestMapping("/report/aj/data-source")
@Validated
public class AjDataSourceController {

    @Resource
    private AjDataSourceService dataSourceService;

    @PostMapping("/create")
    @Operation(summary = "建立 AJ 資料來源")
    @PreAuthorize("@ss.hasPermission('report:aj:data-source:create')")
    @ApiAccessLog(sanitizeKeys = "config")
    public CommonResult<Long> createDataSource(@Valid @RequestBody AjDataSourceSaveReqVO createReqVO) {
        return success(dataSourceService.createDataSource(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "修改 AJ 資料來源")
    @PreAuthorize("@ss.hasPermission('report:aj:data-source:update')")
    @ApiAccessLog(sanitizeKeys = "config")
    public CommonResult<Boolean> updateDataSource(@Valid @RequestBody AjDataSourceSaveReqVO updateReqVO) {
        dataSourceService.updateDataSource(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "刪除 AJ 資料來源")
    @Parameter(name = "id", description = "編號", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('report:aj:data-source:delete')")
    public CommonResult<Boolean> deleteDataSource(@RequestParam("id") Long id) {
        dataSourceService.deleteDataSource(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Operation(summary = "批次刪除 AJ 資料來源")
    @Parameter(name = "ids", description = "編號陣列", required = true)
    @PreAuthorize("@ss.hasPermission('report:aj:data-source:delete')")
    public CommonResult<Boolean> deleteDataSourceList(@RequestParam("ids") List<Long> ids) {
        dataSourceService.deleteDataSourceList(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "獲得 AJ 資料來源")
    @Parameter(name = "id", description = "編號", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('report:aj:data-source:query')")
    public CommonResult<AjDataSourceRespVO> getDataSource(@RequestParam("id") Long id) {
        AjDataSourceDO dataSource = dataSourceService.getDataSource(id);
        if (dataSource == null) {
            return success(null);
        }
        // 解析庫裡的連線配置原文：保持鍵的順序；為空時按空物件處理
        Map<String, Object> config = StrUtil.isBlank(dataSource.getConfig()) ? new LinkedHashMap<>()
                : JsonUtils.parseObjectQuietly(dataSource.getConfig(), new TypeReference<LinkedHashMap<String, Object>>() {});
        if (config == null) {
            throw exception(AJ_DATA_SOURCE_CONFIG_INVALID, "已儲存的連線配置無法解析");
        }
        // 口令一律置空（修改時重新輸入）；HTTP 類的請求頭、請求體原樣返回（編輯需要），沒有時返回空串
        if (config.containsKey(CONFIG_KEY_PASSWORD)) {
            config.put(CONFIG_KEY_PASSWORD, "");
        }
        AjDataSourceTypeEnum type = AjDataSourceTypeEnum.of(dataSource.getType());
        if (type != null && type.isHttp()) {
            config.put(CONFIG_KEY_HEADER, StrUtil.nullToEmpty(MapUtil.getStr(config, CONFIG_KEY_HEADER)));
            config.put(CONFIG_KEY_BODY, StrUtil.nullToEmpty(MapUtil.getStr(config, CONFIG_KEY_BODY)));
            // 第三方權限驗證的請求頭、請求體放帳號、金鑰，同口令一律置空（修改時重新輸入）
            Object auth = config.get(CONFIG_KEY_AUTH);
            if (auth instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> authConfig = (Map<String, Object>) auth;
                authConfig.put(CONFIG_KEY_HEADER, "");
                authConfig.put(CONFIG_KEY_BODY, "");
            }
        }
        AjDataSourceRespVO respVO = BeanUtils.toBean(dataSource, AjDataSourceRespVO.class);
        respVO.setConfig(JsonUtils.toJsonString(config));
        return success(respVO);
    }

    @GetMapping("/page")
    @Operation(summary = "獲得 AJ 資料來源分頁")
    @PreAuthorize("@ss.hasPermission('report:aj:data-source:query')")
    public CommonResult<PageResult<AjDataSourceRespVO>> getDataSourcePage(@Valid AjDataSourcePageReqVO pageReqVO) {
        PageResult<AjDataSourceDO> pageResult = dataSourceService.getDataSourcePage(pageReqVO);
        PageResult<AjDataSourceRespVO> result = BeanUtils.toBean(pageResult, AjDataSourceRespVO.class);
        result.getList().forEach(item -> item.setConfig(null)); // 分頁不返回連線配置
        return success(result);
    }

    @GetMapping("/simple-list")
    @Operation(summary = "獲得 AJ 資料來源精簡列表", description = "只包含開啟、且型別可用的資料來源，主要用於資料集的下拉選項")
    public CommonResult<List<AjDataSourceRespVO>> getSimpleDataSourceList() {
        List<String> types = convertList(dataSourceService.getDataSourceTypeList(), item -> item.getKey().getType());
        List<AjDataSourceDO> list = dataSourceService.getDataSourceList(CommonStatusEnum.ENABLE.getStatus(), types);
        // 只返回編碼、名稱、型別：登入即可存取，不能帶出連線配置等欄位
        return success(convertList(list, dataSource -> new AjDataSourceRespVO()
                .setCode(dataSource.getCode()).setName(dataSource.getName()).setType(dataSource.getType())));
    }

    @PostMapping("/test-connection")
    @Operation(summary = "測試 AJ 資料來源連線")
    @PreAuthorize("@ss.hasPermission('report:aj:data-source:query')")
    @ApiAccessLog(sanitizeKeys = "config")
    public CommonResult<Boolean> testConnection(@Valid @RequestBody AjDataSourceTestReqVO reqVO) {
        dataSourceService.testConnection(reqVO);
        return success(true);
    }

    @GetMapping("/type-list")
    @Operation(summary = "獲得 AJ 資料來源型別的連線表單欄位", description = "主要用於資料來源的新增、修改表單；型別名稱、排序、啟用取宿主字典")
    public CommonResult<List<AjDataSourceTypeRespVO>> getDataSourceTypeList() {
        return success(convertList(Arrays.asList(AjDataSourceTypeEnum.values()), type -> new AjDataSourceTypeRespVO(type.getType(),
                convertList(type.getFormItems(), item -> {
                    // 表單控制元件：口令用密碼框，地址、請求頭、請求體用多行文字
                    String name = item.getLabel();
                    boolean password = CONFIG_KEY_PASSWORD.equals(name);
                    boolean textarea = CONFIG_KEY_HEADER.equals(name) || CONFIG_KEY_BODY.equals(name)
                            || CONFIG_KEY_JDBC_URL.equals(name) || CONFIG_KEY_API_URL.equals(name)
                            || CONFIG_KEY_CONNECT_URL.equals(name);
                    boolean required = CONFIG_KEY_DRIVER_NAME.equals(name) || CONFIG_KEY_JDBC_URL.equals(name)
                            || CONFIG_KEY_API_URL.equals(name) || CONFIG_KEY_METHOD.equals(name)
                            || CONFIG_KEY_CONNECT_URL.equals(name) || CONFIG_KEY_HOST.equals(name) || CONFIG_KEY_PORT.equals(name)
                            || (CONFIG_KEY_DATABASE.equals(name) && type.isMongodb()); // Redis 的庫編號可空，按 0
                    // 口令不給預設值：源字典裡的預設口令只作示例，不預填
                    String defaultValue = password ? "" : item.getValue();
                    String inputType = password ? "password" : (textarea ? "textarea" : "text");
                    return new AjDataSourceTypeRespVO.Field(name, item.getLabelValue(), required, defaultValue, inputType, defaultValue);
                }))));
    }

}
