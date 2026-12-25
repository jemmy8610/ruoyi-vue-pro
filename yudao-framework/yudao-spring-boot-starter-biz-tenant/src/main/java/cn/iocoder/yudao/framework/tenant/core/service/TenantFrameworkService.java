package cn.iocoder.yudao.framework.tenant.core.service;

import java.util.List;

/**
 * Tenant 框架 Service 介面，定義取得租戶資訊
 *
 * @author 芋道原始碼
 */
public interface TenantFrameworkService {

    /**
     * 獲得所有租戶
     *
     * @return 租戶編號陣列
     */
    List<Long> getTenantIdList();

    /**
     * 驗證租戶是否合法
     *
     * @param id 租戶編號
     */
    void validTenant(Long id);

}
