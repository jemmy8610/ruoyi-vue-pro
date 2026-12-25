package cn.iocoder.yudao.module.orderfood.dal.dataobject.product;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

import java.math.BigDecimal;

/**
 * 商品 DO
 */
@TableName("orderfood_product")
@Data
@EqualsAndHashCode(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductDO extends BaseDO {

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 所屬門店
     */
    private String storeName;
    /**
     * 商品名稱
     */
    private String name;
    /**
     * 商品分類編號
     */
    private Long categoryId;
    /**
     * 商品封面圖
     */
    private String picUrl;
    /**
     * 商品輪播圖（JSON 陣列字串）
     */
    private String sliderPicUrls;
    /**
     * 商品簡介
     */
    private String introduction;
    /**
     * 商品詳情（HTML）
     */
    private String description;
    /**
     * 售價
     */
    private BigDecimal price;
    /**
     * 成本價
     */
    private BigDecimal costPrice;
    /**
     * 原價（市場價）
     */
    private BigDecimal marketPrice;
    /**
     * 規格型別（0 單規格 1 多規格）
     */
    private Integer specType;
    /**
     * 規格組定義（JSON 陣列字串）
     */
    private String specItems;
    /**
     * 贈送積分
     */
    private Integer giveIntegral;
    /**
     * 排序
     */
    private Integer sort;
    /**
     * 上架狀態（1 上架 0 下架）
     */
    private Integer status;

}
