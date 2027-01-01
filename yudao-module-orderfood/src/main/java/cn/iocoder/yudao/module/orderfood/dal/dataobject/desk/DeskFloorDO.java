package cn.iocoder.yudao.module.orderfood.dal.dataobject.desk;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 門店樓層 DO
 * <p>
 * 資料庫層另有產生欄位 active_name 供邏輯刪除安全唯一索引使用，不映射至 Java 欄位。
 */
@TableName("orderfood_desk_floor")
@Data
@EqualsAndHashCode(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeskFloorDO extends BaseDO {

    /**
     * 樓層編號
     */
    @TableId
    private Long id;
    /**
     * 所屬門店
     */
    private String storeName;
    /**
     * 樓層名稱（如 1F、2F、B1、頂樓）
     */
    private String name;
    /**
     * 排序
     */
    private Integer sortOrder;
    /**
     * 狀態（1 啟用 0 停用）
     */
    private Integer status;

}
