package cn.iocoder.yudao.module.infra.dal.dataobject.config;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.infra.enums.config.ConfigTypeEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 參數設定表
 *
 * @author 芋道原始碼
 */
@TableName("infra_config")
@KeySequence("infra_config_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@TenantIgnore
public class ConfigDO extends BaseDO {

    /**
     * 引數主鍵
     */
    @TableId
    private Long id;
    /**
     * 引數分類
     */
    private String category;
    /**
     * 引數名稱
     */
    private String name;
    /**
     * 參數鍵名
     *
     * 支援多 DB 型別時，無法直接使用 key + @TableField("config_key") 來實現轉換，原因是 "config_key" AS key 而存在報錯
     */
    private String configKey;
    /**
     * 參數鍵值
     */
    private String value;
    /**
     * 引數型別
     *
     * 列舉 {@link ConfigTypeEnum}
     */
    private Integer type;
    /**
     * 是否可見
     *
     * 不可見的引數，一般是敏感引數，前端不可取得
     */
    private Boolean visible;
    /**
     * 備註
     */
    private String remark;

}
