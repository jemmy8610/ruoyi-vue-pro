package cn.iocoder.yudao.module.orderfood.dal.dataobject.desk;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 桌號分類 DO
 */
@TableName("orderfood_desk_category")
@Data
@EqualsAndHashCode(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeskCategoryDO extends BaseDO {

    /**
     * 分類編號
     */
    @TableId
    private Long id;
    /**
     * 所屬門店
     */
    private String storeName;
    /**
     * 分類名稱
     */
    private String name;
    /**
     * 人數
     */
    private Integer peopleCount;
    /**
     * 分類排序
     */
    private Integer sort;
    /**
     * 開啟狀態（0 開啟 1 關閉）
     */
    private Integer status;

}
