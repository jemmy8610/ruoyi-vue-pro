package cn.iocoder.yudao.module.system.dal.dataobject.sms;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.mybatis.core.type.IntegerBooleanTypeHandler;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 手機驗證碼 DO
 *
 * idx_mobile 索引：基於 {@link #mobile} 欄位
 *
 * @author 芋道原始碼
 */
@TableName(value = "system_sms_code", autoResultMap = true)
@KeySequence("system_sms_code_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TenantIgnore
public class SmsCodeDO extends BaseDO {

    /**
     * 編號
     */
    private Long id;
    /**
     * 手機號碼
     */
    private String mobile;
    /**
     * 驗證碼
     */
    private String code;
    /**
     * 傳送場景
     *
     * 列舉 {@link SmsCodeDO}
     */
    private Integer scene;
    /**
     * 建立 IP
     */
    private String createIp;
    /**
     * 今日傳送的第幾條
     */
    private Integer todayIndex;
    /**
     * 是否使用
     */
    @TableField(typeHandler = IntegerBooleanTypeHandler.class)
    private Boolean used;
    /**
     * 使用時間
     */
    private LocalDateTime usedTime;
    /**
     * 使用 IP
     */
    private String usedIp;

}
