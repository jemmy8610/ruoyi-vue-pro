package cn.iocoder.yudao.module.system.dal.dataobject.dict;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

/**
 * 字典資料表
 *
 * @author ruoyi
 */
@TableName("system_dict_data")
@KeySequence("system_dict_data_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@TenantIgnore
public class DictDataDO extends BaseDO {

    /**
     * 字典資料編號
     */
    @TableId
    private Long id;
    /**
     * 字典排序
     */
    private Integer sort;
    /**
     * 字典標籤
     */
    private String label;
    /**
     * 字典值
     */
    private String value;
    /**
     * 字典型別
     *
     * 冗餘 {@link DictDataDO#getDictType()}
     */
    private String dictType;
    /**
     * 狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;
    /**
     * 顏色型別
     *
     * 對應到 element-ui 為 default、primary、success、info、warning、danger
     */
    private String colorType;
    /**
     * css 樣式
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String cssClass;
    /**
     * 備註
     */
    private String remark;

}
