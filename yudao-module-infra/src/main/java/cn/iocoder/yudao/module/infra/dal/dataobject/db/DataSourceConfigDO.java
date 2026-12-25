package cn.iocoder.yudao.module.infra.dal.dataobject.db;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.mybatis.core.type.EncryptTypeHandler;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 資料來源設定
 *
 * @author 芋道原始碼
 */
@TableName(value = "infra_data_source_config", autoResultMap = true)
@KeySequence("infra_data_source_config_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@TenantIgnore
public class DataSourceConfigDO extends BaseDO {

    /**
     * 主鍵編號 - Master 資料來源
     */
    public static final Long ID_MASTER = 0L;

    /**
     * 主鍵編號
     */
    private Long id;
    /**
     * 連線名
     */
    private String name;

    /**
     * 資料來源連線
     */
    private String url;
    /**
     * 使用者名稱
     */
    private String username;
    /**
     * 密碼
     */
    @TableField(typeHandler = EncryptTypeHandler.class)
    private String password;

}
