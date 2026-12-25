package cn.iocoder.yudao.module.report.controller.admin.ajreport.share;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.*;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.share.AjShareDO;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;

/**
 * 管理後台 - AJ 報表分享
 *
 * 遷移自 AJ-Report 的報表分享。分享碼（口令）只在建立響應裡出現一次，其他介面都不返回
 *
 * @author 芋道原始碼
 */
@Tag(name = "管理後台 - AJ 報表分享")
@RestController
@RequestMapping("/report/aj/share")
@Validated
public class AjShareController {

    @Resource
    private AjShareService shareService;

    @PostMapping("/create")
    @Operation(summary = "建立 AJ 報表分享", description = "按報表型別要求 report:aj:dashboard:share（大屏）、report:aj:document:share（Excel、Word、PDF）或 report:aj:print:share（列印範本），在 Service 裡判斷")
    public CommonResult<AjShareCreateRespVO> createShare(@Valid @RequestBody AjShareCreateReqVO createReqVO) {
        return success(shareService.createShare(createReqVO));
    }

    @GetMapping("/page")
    @Operation(summary = "獲得 AJ 報表分享分頁")
    @PreAuthorize("@ss.hasPermission('report:aj:share:query')")
    public CommonResult<PageResult<AjShareRespVO>> getSharePage(@Valid AjSharePageReqVO pageReqVO) {
        PageResult<AjShareDO> pageResult = shareService.getSharePage(pageReqVO);
        return success(new PageResult<>(convertList(pageResult.getList(), share -> BeanUtils.toBean(share, AjShareRespVO.class,
                respVO -> respVO.setPasswordEnabled(StrUtil.isNotEmpty(share.getPassword())))), pageResult.getTotal()));
    }

    @PutMapping("/delay")
    @Operation(summary = "延期 AJ 報表分享", description = "在原過期時間上順延；不重新生成權杖種子，已開啟頁面持有的訪問權杖繼續可用")
    @PreAuthorize("@ss.hasPermission('report:aj:share:delay')")
    public CommonResult<Boolean> delayShare(@Valid @RequestBody AjShareDelayReqVO delayReqVO) {
        shareService.delayShare(delayReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "刪除 AJ 報表分享")
    @Parameter(name = "id", description = "編號", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('report:aj:share:delete')")
    public CommonResult<Boolean> deleteShare(@RequestParam("id") Long id) {
        shareService.deleteShare(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Operation(summary = "批次刪除 AJ 報表分享")
    @Parameter(name = "ids", description = "編號陣列", required = true)
    @PreAuthorize("@ss.hasPermission('report:aj:share:delete')")
    public CommonResult<Boolean> deleteShareList(@RequestParam("ids") List<Long> ids) {
        shareService.deleteShareList(ids);
        return success(true);
    }

}
