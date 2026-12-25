package cn.iocoder.yudao.module.system.controller.admin.mail.vo.log;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Schema(description = "管理後台 - 郵件日誌 Response VO")
@Data
public class MailLogRespVO {

    @Schema(description = "編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "31020")
    private Long id;

    @Schema(description = "使用者編號", example = "30883")
    private Long userId;

    @Schema(description = "使用者型別，參見 UserTypeEnum 列舉", example = "2")
    private Byte userType;

    @Schema(description = "接收電子信箱", requiredMode = Schema.RequiredMode.REQUIRED, example = "user1@example.com, user2@example.com")
    private List<String> toMails;

    @Schema(description = "抄送電子信箱", requiredMode = Schema.RequiredMode.REQUIRED, example = "user3@example.com, user4@example.com")
    private List<String> ccMails;

    @Schema(description = "密送電子信箱", requiredMode = Schema.RequiredMode.REQUIRED, example = "user5@example.com, user6@example.com")
    private List<String> bccMails;

    @Schema(description = "信箱帳號編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "18107")
    private Long accountId;

    @Schema(description = "傳送電子信箱", requiredMode = Schema.RequiredMode.REQUIRED, example = "85757@qq.com")
    private String fromMail;

    @Schema(description = "範本編號", requiredMode = Schema.RequiredMode.REQUIRED, example = "5678")
    private Long templateId;

    @Schema(description = "範本編碼", requiredMode = Schema.RequiredMode.REQUIRED, example = "test_01")
    private String templateCode;

    @Schema(description = "範本傳送人名稱", example = "李四")
    private String templateNickname;

    @Schema(description = "郵件標題", requiredMode = Schema.RequiredMode.REQUIRED, example = "測試標題")
    private String templateTitle;

    @Schema(description = "郵件內容", requiredMode = Schema.RequiredMode.REQUIRED, example = "測試內容")
    private String templateContent;

    @Schema(description = "郵件引數", requiredMode = Schema.RequiredMode.REQUIRED)
    private Map<String, Object> templateParams;

    @Schema(description = "傳送狀態，參見 MailSendStatusEnum 列舉", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Byte sendStatus;

    @Schema(description = "傳送時間")
    private LocalDateTime sendTime;

    @Schema(description = "傳送返回的訊息 ID", example = "28568")
    private String sendMessageId;

    @Schema(description = "傳送異常")
    private String sendException;

    @Schema(description = "建立時間", requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime createTime;

}
