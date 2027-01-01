package cn.iocoder.yudao.module.orderfood.controller.app.desk;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskRespVO;
import cn.iocoder.yudao.module.orderfood.controller.app.desk.vo.AppDeskRespVO;
import cn.iocoder.yudao.module.orderfood.service.desk.DeskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.annotation.security.PermitAll;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.module.orderfood.enums.ErrorCodeConstants.DESK_DISABLED;
import static cn.iocoder.yudao.module.orderfood.enums.ErrorCodeConstants.DESK_NOT_EXISTS;

@Tag(name = "使用者 APP - 掃碼桌號")
@RestController
@RequestMapping("/orderfood/desk")
@Validated
public class AppDeskController {

    @Resource
    private DeskService deskService;

    @GetMapping("/get")
    @Operation(summary = "依編號取得啟用中的桌號資訊（供掃碼點餐使用）")
    @Parameter(name = "id", description = "桌號編號", required = true, example = "4")
    @PermitAll
    public CommonResult<AppDeskRespVO> getDesk(@RequestParam("id") Long id) {
        DeskRespVO desk = deskService.getDesk(id);
        if (desk == null) {
            throw exception(DESK_NOT_EXISTS);
        }
        if (!Objects.equals(desk.getStatus(), 1)) {
            throw exception(DESK_DISABLED);
        }
        AppDeskRespVO resp = new AppDeskRespVO();
        resp.setId(desk.getId());
        resp.setStoreName(desk.getStoreName());
        resp.setNumber(desk.getNumber());
        resp.setName(desk.getName());
        resp.setFloorName(desk.getFloorName());
        resp.setCategoryName(desk.getCategoryName());
        return success(resp);
    }

}
