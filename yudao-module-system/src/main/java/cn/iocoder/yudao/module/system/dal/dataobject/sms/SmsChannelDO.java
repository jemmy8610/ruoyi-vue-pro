package cn.iocoder.yudao.module.system.dal.dataobject.sms;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.system.framework.sms.core.enums.SmsChannelEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 簡訊渠道 DO
 *
 * @author zzf
 * @since 2021-01-25
 */
@TableName(value = "system_sms_channel", autoResultMap = true)
@KeySequence("system_sms_channel_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@TenantIgnore
public class SmsChannelDO extends BaseDO {

    /**
     * 渠道編號
     */
    private Long id;
    /**
     * 簡訊簽名
     */
    private String signature;
    /**
     * 渠道編碼
     *
     * 列舉 {@link SmsChannelEnum}
     */
    private String code;
    /**
     * 啟用狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;
    /**
     * 備註
     */
    private String remark;
    /**
     * 簡訊 API 的帳號
     */
    private String apiKey;
    /**
     * 簡訊 API 的金鑰
     */
    private String apiSecret;
    /**
     * 簡訊傳送回撥 URL
     */
    private String callbackUrl;

}
