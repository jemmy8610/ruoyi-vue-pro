package cn.iocoder.yudao.module.orderfood.dal.dataobject.desk;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 門店桌號 DO
 * <p>
 * 資料庫層另有產生欄位 active_number 供邏輯刪除安全唯一索引使用，不映射至 Java 欄位。
 */
@TableName("orderfood_desk")
@Data
@EqualsAndHashCode(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeskDO extends BaseDO {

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
     * 桌號分類編號（允許清空）
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long categoryId;
    /**
     * 樓層編號（NULL 表示未分樓層或門店未啟用樓層，允許清空）
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long floorId;
    /**
     * 桌號（全店唯一）
     */
    @TableField("`number`")
    private String number;
    /**
     * 桌號名稱
     */
    private String name;
    /**
     * 桌面圖片
     */
    private String picUrl;
    /**
     * 備註
     */
    private String remark;
    /**
     * 下單數
     */
    private Integer orderCount;
    /**
     * 消費金額
     */
    private BigDecimal consumeAmount;
    /**
     * 上次下單時間
     */
    private LocalDateTime lastOrderTime;
    /**
     * 狀態（1 啟用 0 停用）
     */
    private Integer status;

}
