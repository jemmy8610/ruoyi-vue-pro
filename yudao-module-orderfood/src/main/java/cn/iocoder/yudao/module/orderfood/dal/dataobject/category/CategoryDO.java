package cn.iocoder.yudao.module.orderfood.dal.dataobject.category;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 商品分類 DO
 */
@TableName("orderfood_category")
@Data
@EqualsAndHashCode(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryDO extends BaseDO {

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 分類名稱
     */
    private String name;
    /**
     * 所屬門店
     */
    private String storeName;
    /**
     * 分類圖片
     */
    private String picUrl;
    /**
     * 分類排序
     */
    private Integer sort;
    /**
     * 開啟狀態（0 開啟 1 關閉）
     */
    private Integer status;
    /**
     * 分類描述
     */
    private String description;

}
