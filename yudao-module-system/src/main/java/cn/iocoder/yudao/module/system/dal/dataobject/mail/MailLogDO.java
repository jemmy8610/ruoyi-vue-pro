package cn.iocoder.yudao.module.system.dal.dataobject.mail;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.mybatis.core.type.StringListTypeHandler;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.system.enums.mail.MailSendStatusEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.Jackson3TypeHandler;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 信箱日誌 DO
 * 記錄每一次郵件的傳送
 *
 * @author wangjingyi
 * @since 2022-03-21
 */
@TableName(value = "system_mail_log", autoResultMap = true)
@KeySequence("system_mail_log_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@TenantIgnore
public class MailLogDO extends BaseDO implements Serializable {

    /**
     * 日誌編號，自增
     */
    private Long id;

    /**
     * 使用者編碼
     */
    private Long userId;
    /**
     * 使用者型別
     *
     * 列舉 {@link UserTypeEnum}
     */
    private Integer userType;

    /**
     * 接收電子信箱
     */
    @TableField(typeHandler = StringListTypeHandler.class)
    private List<String> toMails;
    /**
     * 接收電子信箱
     */
    @TableField(typeHandler = StringListTypeHandler.class)
    private List<String> ccMails;
    /**
     * 密送電子信箱
     */
    @TableField(typeHandler = StringListTypeHandler.class)
    private List<String> bccMails;

    /**
     * 信箱帳號編號
     *
     * 關聯 {@link MailAccountDO#getId()}
     */
    private Long accountId;
    /**
     * 傳送電子信箱
     *
     * 冗餘 {@link MailAccountDO#getMail()}
     */
    private String fromMail;

    // ========= 範本相關欄位 =========
    /**
     * 範本編號
     *
     * 關聯 {@link MailTemplateDO#getId()}
     */
    private Long templateId;
    /**
     * 範本編碼
     *
     * 冗餘 {@link MailTemplateDO#getCode()}
     */
    private String templateCode;
    /**
     * 範本傳送人名稱
     *
     * 冗餘 {@link MailTemplateDO#getNickname()}
     */
    private String templateNickname;
    /**
     * 範本標題
     */
    private String templateTitle;
    /**
     * 範本內容
     *
     * 基於 {@link MailTemplateDO#getContent()} 格式化後的內容
     */
    private String templateContent;
    /**
     * 範本引數
     *
     * 基於 {@link MailTemplateDO#getParams()} 輸入後的引數
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private Map<String, Object> templateParams;

    // ========= 傳送相關欄位 =========
    /**
     * 傳送狀態
     *
     * 列舉 {@link MailSendStatusEnum}
     */
    private Integer sendStatus;
    /**
     * 傳送時間
     */
    private LocalDateTime sendTime;
    /**
     * 傳送返回的訊息 ID
     */
    private String sendMessageId;
    /**
     * 傳送異常
     */
    private String sendException;

}
