package cn.iocoder.yudao.module.system.controller.admin.mail.vo.account;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理後台 - 信箱帳號分頁 Request VO")
@Data
public class MailAccountPageReqVO extends PageParam {

    @Schema(description = "信箱", requiredMode = Schema.RequiredMode.REQUIRED, example = "yudaoyuanma@123.com")
    private String mail;

    @Schema(description = "使用者名稱" , requiredMode = Schema.RequiredMode.REQUIRED , example = "yudao")
    private String username;

}
