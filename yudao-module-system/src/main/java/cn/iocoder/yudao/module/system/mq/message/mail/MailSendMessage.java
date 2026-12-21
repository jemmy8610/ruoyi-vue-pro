package cn.iocoder.yudao.module.system.mq.message.mail;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.File;
import java.util.Collection;

/**
 * 郵箱傳送訊息
 *
 * @author 芋道原始碼
 */
@Data
public class MailSendMessage {

    /**
     * 郵件日誌編號
     */
    @NotNull(message = "郵件日誌編號不能為空")
    private Long logId;
    /**
     * 接收郵件地址
     */
    @NotEmpty(message = "接收郵件地址不能為空")
    private Collection<String> toMails;
    /**
     * 抄送郵件地址
     */
    private Collection<String> ccMails;
    /**
     * 密送郵件地址
     */
    private Collection<String> bccMails;
    /**
     * 郵件帳號編號
     */
    @NotNull(message = "郵件帳號編號不能為空")
    private Long accountId;

    /**
     * 郵件發件人
     */
    private String nickname;
    /**
     * 郵件標題
     */
    @NotEmpty(message = "郵件標題不能為空")
    private String title;
    /**
     * 郵件內容
     */
    @NotEmpty(message = "郵件內容不能為空")
    private String content;

    /**
     * 附件
     */
    private File[] attachments;

}
