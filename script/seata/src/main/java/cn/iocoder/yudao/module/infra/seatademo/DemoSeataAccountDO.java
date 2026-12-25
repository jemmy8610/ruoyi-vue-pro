package cn.iocoder.yudao.module.infra.seatademo;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 分散式事務示例帳戶 DO
 *
 * 位於 yudao_seata_account 演示庫，對應 seata_account 資料來源
 *
 * @author 芋道原始碼
 */
@TableName("demo_seata_account")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DemoSeataAccountDO extends TenantBaseDO {

    /**
     * 帳戶編號
     */
    @TableId
    private Long id;
    /**
     * 使用者編號
     *
     * 同一個租戶下唯一
     */
    private Long userId;
    /**
     * 餘額，單位：分
     */
    private Integer balance;

}
