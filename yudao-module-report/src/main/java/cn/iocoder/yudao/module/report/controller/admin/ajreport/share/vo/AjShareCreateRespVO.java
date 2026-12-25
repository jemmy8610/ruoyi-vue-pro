package cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Schema(description = "管理後台 - AJ 報表分享建立 Response VO；分享碼（password）只在這裡返回一次")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AjShareCreateRespVO {

    @Schema(description = "分享編碼", example = "aB3dE5gH")
    private String code;

    @Schema(description = "分享連結：應用內路徑，前端按目前站點和部署路徑補全為完整地址", example = "/report/aj/share-link/aB3dE5gH")
    private String url;

    @Schema(description = "分享碼（4 位口令），沒有設定時為 null；僅此一次返回，之後任何介面都不再返回", example = "a1b2")
    private String password;

    @Schema(description = "過期時間")
    private LocalDateTime expireTime;

}
