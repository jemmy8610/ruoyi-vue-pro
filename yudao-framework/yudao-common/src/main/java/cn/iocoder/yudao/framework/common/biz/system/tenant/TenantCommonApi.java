package cn.iocoder.yudao.framework.common.biz.system.tenant;

import java.util.List;

/**
 * 多租戶的 API 介面
 *
 * @author 芋道原始碼
 */
public interface TenantCommonApi {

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
    void validateTenant(Long id);

}
