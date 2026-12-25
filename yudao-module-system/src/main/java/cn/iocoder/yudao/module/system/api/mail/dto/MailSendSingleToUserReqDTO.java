package cn.iocoder.yudao.module.system.api.mail.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.File;
import java.util.List;
import java.util.Map;

/**
 * 郵件傳送 Request DTO
 *
 * @author wangjingqi
 */
@Data
public class MailSendSingleToUserReqDTO {

    /**
     * 使用者編號
     *
     * 如果非空，則載入對應使用者的信箱，新增到 {@link #toMails} 中
     */
    private Long userId;

    /**
     * 收件信箱
     */
    private List<@Email String> toMails;
    /**
     * 抄送信箱
     */
    private List<@Email String> ccMails;
    /**
     * 密送信箱
     */
    private List<@Email String> bccMails;


    /**
     * 郵件範本編號
     */
    @NotNull(message = "郵件範本編號不能為空")
    private String templateCode;
    /**
     * 郵件範本引數
     */
    private Map<String, Object> templateParams;

    /**
     * 附件
     */
    private File[] attachments;

}
