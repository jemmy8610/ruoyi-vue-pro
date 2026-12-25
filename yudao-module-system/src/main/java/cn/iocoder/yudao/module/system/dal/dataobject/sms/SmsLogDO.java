package cn.iocoder.yudao.module.system.dal.dataobject.sms;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.system.enums.sms.SmsReceiveStatusEnum;
import cn.iocoder.yudao.module.system.enums.sms.SmsSendStatusEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.Jackson3TypeHandler;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 簡訊日誌 DO
 *
 * @author zzf
 * @since 2021-01-25
 */
@TableName(value = "system_sms_log", autoResultMap = true)
@KeySequence("system_sms_log_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@TenantIgnore
public class SmsLogDO extends BaseDO {

    /**
     * 自增編號
     */
    private Long id;

    // ========= 渠道相關欄位 =========

    /**
     * 簡訊渠道編號
     *
     * 關聯 {@link SmsChannelDO#getId()}
     */
    private Long channelId;
    /**
     * 簡訊渠道編碼
     *
     * 冗餘 {@link SmsChannelDO#getCode()}
     */
    private String channelCode;

    // ========= 範本相關欄位 =========

    /**
     * 範本編號
     *
     * 關聯 {@link SmsTemplateDO#getId()}
     */
    private Long templateId;
    /**
     * 範本編碼
     *
     * 冗餘 {@link SmsTemplateDO#getCode()}
     */
    private String templateCode;
    /**
     * 簡訊型別
     *
     * 冗餘 {@link SmsTemplateDO#getType()}
     */
    private Integer templateType;
    /**
     * 基於 {@link SmsTemplateDO#getContent()} 格式化後的內容
     */
    private String templateContent;
    /**
     * 基於 {@link SmsTemplateDO#getParams()} 輸入後的引數
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private Map<String, Object> templateParams;
    /**
     * 簡訊 API 的範本編號
     *
     * 冗餘 {@link SmsTemplateDO#getApiTemplateId()}
     */
    private String apiTemplateId;

    // ========= 手機相關欄位 =========

    /**
     * 手機號碼
     */
    private String mobile;
    /**
     * 使用者編號
     */
    private Long userId;
    /**
     * 使用者型別
     *
     * 列舉 {@link UserTypeEnum}
     */
    private Integer userType;

    // ========= 傳送相關欄位 =========

    /**
     * 傳送狀態
     *
     * 列舉 {@link SmsSendStatusEnum}
     */
    private Integer sendStatus;
    /**
     * 傳送時間
     */
    private LocalDateTime sendTime;
    /**
     * 簡訊 API 傳送結果的編碼
     *
     * 由於第三方的錯誤碼可能是字串，所以使用 String 型別
     */
    private String apiSendCode;
    /**
     * 簡訊 API 傳送失敗的提示
     */
    private String apiSendMsg;
    /**
     * 簡訊 API 傳送返回的唯一請求 ID
     *
     * 用於和簡訊 API 進行定位於排錯
     */
    private String apiRequestId;
    /**
     * 簡訊 API 傳送返回的序號
     *
     * 用於和簡訊 API 平台的傳送記錄關聯
     */
    private String apiSerialNo;

    // ========= 接收相關欄位 =========

    /**
     * 接收狀態
     *
     * 列舉 {@link SmsReceiveStatusEnum}
     */
    private Integer receiveStatus;
    /**
     * 接收時間
     */
    private LocalDateTime receiveTime;
    /**
     * 簡訊 API 接收結果的編碼
     */
    private String apiReceiveCode;
    /**
     * 簡訊 API 接收結果的提示
     */
    private String apiReceiveMsg;

}
