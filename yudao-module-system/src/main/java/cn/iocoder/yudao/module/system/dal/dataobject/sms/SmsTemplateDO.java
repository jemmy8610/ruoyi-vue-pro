package cn.iocoder.yudao.module.system.dal.dataobject.sms;

import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.system.enums.sms.SmsTemplateTypeEnum;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.Jackson3TypeHandler;
import lombok.Data;

import java.util.List;

/**
 * 簡訊範本 DO
 *
 * @author zzf
 * @since 2021-01-25
 */
@TableName(value = "system_sms_template", autoResultMap = true)
@KeySequence("system_sms_template_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@TenantIgnore
public class SmsTemplateDO extends BaseDO {

    /**
     * 自增編號
     */
    private Long id;

    // ========= 範本相關欄位 =========

    /**
     * 簡訊型別
     *
     * 列舉 {@link SmsTemplateTypeEnum}
     */
    private Integer type;
    /**
     * 啟用狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;
    /**
     * 範本編碼，保證唯一
     */
    private String code;
    /**
     * 範本名稱
     */
    private String name;
    /**
     * 範本內容
     *
     * 內容的引數，使用 {} 包括，例如說 {name}
     */
    private String content;
    /**
     * 引數陣列(自動根據內容生成)
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private List<String> params;
    /**
     * 備註
     */
    private String remark;
    /**
     * 簡訊 API 的範本編號
     */
    private String apiTemplateId;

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

}
