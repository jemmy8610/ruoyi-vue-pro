package cn.iocoder.yudao.framework.tenant.core.db;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;

/**
 * 拓展多租戶的 BaseDO 基類
 *
 * @author 芋道原始碼
 */
@Data
public abstract class TenantBaseDO extends BaseDO {

    /**
     * 多租戶編號
     */
    private Long tenantId;

}
