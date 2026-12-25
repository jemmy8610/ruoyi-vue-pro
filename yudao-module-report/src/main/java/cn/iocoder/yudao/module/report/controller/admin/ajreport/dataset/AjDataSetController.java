package cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.common.util.servlet.ServletUtils;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.*;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.dataset.AjDataSetDO;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.AjDataSetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;

@Tag(name = "管理後台 - AJ 資料集")
@RestController
@RequestMapping("/report/aj/data-set")
@Validated
public class AjDataSetController {

    @Resource
    private AjDataSetService dataSetService;

    @PostMapping("/create")
    @Operation(summary = "建立 AJ 資料集", description = "含 JS/Groovy 指令碼時另需 report:aj:data-set:script")
    @PreAuthorize("@ss.hasPermission('report:aj:data-set:create')")
    public CommonResult<Long> createDataSet(@Valid @RequestBody AjDataSetSaveReqVO createReqVO) {
        return success(dataSetService.createDataSet(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "修改 AJ 資料集", description = "指令碼有變化時另需 report:aj:data-set:script")
    @PreAuthorize("@ss.hasPermission('report:aj:data-set:update')")
    public CommonResult<Boolean> updateDataSet(@Valid @RequestBody AjDataSetSaveReqVO updateReqVO) {
        dataSetService.updateDataSet(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "刪除 AJ 資料集", description = "邏輯刪除，連帶邏輯刪除查詢引數、資料轉換")
    @Parameter(name = "id", description = "編號", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('report:aj:data-set:delete')")
    public CommonResult<Boolean> deleteDataSet(@RequestParam("id") Long id) {
        dataSetService.deleteDataSet(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Operation(summary = "批次刪除 AJ 資料集")
    @Parameter(name = "ids", description = "編號陣列", required = true)
    @PreAuthorize("@ss.hasPermission('report:aj:data-set:delete')")
    public CommonResult<Boolean> deleteDataSetList(@RequestParam("ids") List<Long> ids) {
        dataSetService.deleteDataSetList(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "獲得 AJ 資料集", description = "連同查詢引數、資料轉換一起返回")
    @Parameter(name = "id", description = "編號", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('report:aj:data-set:query')")
    public CommonResult<AjDataSetRespVO> getDataSet(@RequestParam("id") Long id) {
        return success(dataSetService.getDataSetDetail(id));
    }

    @GetMapping("/page")
    @Operation(summary = "獲得 AJ 資料集分頁")
    @PreAuthorize("@ss.hasPermission('report:aj:data-set:query')")
    public CommonResult<PageResult<AjDataSetRespVO>> getDataSetPage(@Valid AjDataSetPageReqVO pageReqVO) {
        PageResult<AjDataSetDO> pageResult = dataSetService.getDataSetPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, AjDataSetRespVO.class));
    }

    @PostMapping("/copy")
    @Operation(summary = "複製 AJ 資料集", description = "連同查詢引數、資料轉換；被複制的資料集含指令碼時另需 report:aj:data-set:script")
    @PreAuthorize("@ss.hasPermission('report:aj:data-set:copy')")
    public CommonResult<Long> copyDataSet(@Valid @RequestBody AjDataSetCopyReqVO copyReqVO) {
        return success(dataSetService.copyDataSet(copyReqVO));
    }

    @PostMapping("/test")
    @Operation(summary = "測試預覽 AJ 資料集", description = "請求裡出現 JS/Groovy 轉換或 JS 驗證規則時另需 report:aj:data-set:script；"
            + "例外：帶編號、有 report:aj:data-set:update 許可權，且提交的指令碼與庫裡一致時不需要")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:data-set:create', 'report:aj:data-set:update')")
    public CommonResult<AjDataSetTestRespVO> testDataSet(@Valid @RequestBody AjDataSetTestReqVO testReqVO) {
        return success(dataSetService.testDataSet(testReqVO));
    }

    @GetMapping("/export")
    @Operation(summary = "匯出 AJ 資料集", description = "返回 JSON 檔案流，格式同大屏 ZIP 裡的 dataset.json：資料集連同查詢引數、資料轉換，不含資料來源的連線配置")
    @Parameter(name = "ids", description = "編號陣列", required = true)
    @PreAuthorize("@ss.hasPermission('report:aj:data-set:query')")
    public void exportDataSet(@RequestParam("ids") List<Long> ids, HttpServletResponse response) throws IOException {
        byte[] content = JsonUtils.toJsonByte(dataSetService.exportDataSetList(ids));
        ServletUtils.writeAttachment(response, "dataset.json", content);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "匯入 AJ 資料集", description = "檔案格式同匯出；已存在同編碼的跳過；含 JS/Groovy 指令碼時另需 report:aj:data-set:script")
    @PreAuthorize("@ss.hasPermission('report:aj:data-set:create')")
    public CommonResult<AjDataSetImportRespVO> importDataSet(@RequestParam("file") MultipartFile file) throws IOException {
        return success(dataSetService.importDataSetList(file.getBytes()));
    }

    @PostMapping("/verify-param")
    @Operation(summary = "驗證 AJ 資料集查詢引數", description = "執行 JS 驗證規則，返回布林或替換後的字串")
    @PreAuthorize("@ss.hasPermission('report:aj:data-set:script')")
    public CommonResult<Object> verifyDataSetParam(@Valid @RequestBody AjDataSetParamVerifyReqVO verifyReqVO) {
        return success(dataSetService.verifyDataSetParam(verifyReqVO));
    }

    @GetMapping("/simple-list")
    @Operation(summary = "獲得開啟的 AJ 資料集精簡列表", description = "登入即可")
    public CommonResult<List<AjDataSetRespVO>> getSimpleDataSetList() {
        List<AjDataSetDO> list = dataSetService.getDataSetListByStatus(CommonStatusEnum.ENABLE.getStatus());
        // 只返回編號、編碼、名稱、描述、型別：登入即可存取，不能帶出查詢內容、結果樣例等欄位
        return success(convertList(list, dataSet -> new AjDataSetRespVO().setId(dataSet.getId())
                .setCode(dataSet.getCode()).setName(dataSet.getName())
                .setDescription(dataSet.getDescription()).setType(dataSet.getType())));
    }

    @GetMapping("/get-by-code")
    @Operation(summary = "按編碼獲得 AJ 資料集（最少披露）", description = "大屏、Excel、Word、PDF、列印範本設計器繫結資料集使用；"
            + "資料集查詢、大屏設計、資料報表（Excel、Word、PDF）設計、列印範本設計許可權任一即可；不返回 query、sourceCode、指令碼、sampleResult")
    @Parameter(name = "setCode", description = "資料集編碼", required = true, example = "order_list")
    @PreAuthorize("@ss.hasAnyPermissions('report:aj:data-set:query', 'report:aj:dashboard:design', 'report:aj:document:design', 'report:aj:print:design')")
    public CommonResult<AjDataSetCodeRespVO> getDataSetByCode(@RequestParam("setCode") String setCode) {
        return success(dataSetService.getDataSetByCode(setCode));
    }

}
