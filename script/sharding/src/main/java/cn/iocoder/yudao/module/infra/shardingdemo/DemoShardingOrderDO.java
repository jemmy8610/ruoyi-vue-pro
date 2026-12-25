package cn.iocoder.yudao.module.infra.shardingdemo;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 分庫分表示例訂單 DO
 *
 * 邏輯表 demo_sharding_order，按 userId 分佈到 2 個庫 × 每庫 2 張表，規則見 sharding/sharding.yaml
 *
 * @author 芋道原始碼
 */
@TableName("demo_sharding_order")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DemoShardingOrderDO extends TenantBaseDO {

    /**
     * 編號
     *
     * 分庫分表後無法使用資料庫自增，由 MyBatis Plus 的雪花演算法生成全域性唯一編號
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    /**
     * 使用者編號，即分片鍵
     *
     * 新增時必須有值，建立後不允許修改
     */
    private Long userId;
    /**
     * 訂單名稱
     */
    private String name;

}
