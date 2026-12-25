package cn.iocoder.yudao.module.report.controller.admin.ureport2;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.report.controller.admin.ureport2.vo.UReport2FilePageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ureport2.vo.UReport2FileRespVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ureport2.UReport2FileDO;
import cn.iocoder.yudao.module.report.service.ureport2.UReport2FileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

/**
 * 管理後台 - UReport2 報表範本
 *
 * 範本的新建、設計、預覽由 UReport2 自帶的頁面完成，這裡只提供列表與刪除；許可權與 UReport2 設計器一致
 *
 * @author 芋道原始碼
 */
@Tag(name = "管理後台 - UReport2 報表範本")
@RestController
@RequestMapping("/report/ureport2/file")
@Validated
public class UReport2FileController {

    @Resource
    private UReport2FileService ureport2FileService;

    @DeleteMapping("/delete")
    @Operation(summary = "刪除 UReport2 報表範本")
    @Parameter(name = "id", description = "編號", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('report:ureport:design')")
    public CommonResult<Boolean> deleteFile(@RequestParam("id") Long id) {
        ureport2FileService.deleteFile(id);
        return success(true);
    }

    @GetMapping("/page")
    @Operation(summary = "獲得 UReport2 報表範本分頁")
    @PreAuthorize("@ss.hasAnyPermissions('report:ureport:query', 'report:ureport:design')")
    public CommonResult<PageResult<UReport2FileRespVO>> getFilePage(@Valid UReport2FilePageReqVO pageReqVO) {
        PageResult<UReport2FileDO> pageResult = ureport2FileService.getFilePage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, UReport2FileRespVO.class));
    }

}
