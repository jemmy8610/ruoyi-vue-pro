package cn.iocoder.yudao.module.system.seatademo;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 分散式事務示例訂單 DO
 *
 * 位於 yudao_seata_order 演示庫，對應 seata_order 資料來源
 *
 * @author 芋道原始碼
 */
@TableName("demo_seata_order")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DemoSeataOrderDO extends TenantBaseDO {

    /**
     * 訂單編號
     *
     * 由呼叫方傳入，作為冪等主鍵：重複的下單請求會因主鍵衝突失敗，不會重複扣減餘額
     */
    @TableId(type = IdType.INPUT)
    private Long id;
    /**
     * 使用者編號
     */
    private Long userId;
    /**
     * 訂單金額，單位：分
     */
    private Integer amount;

}
