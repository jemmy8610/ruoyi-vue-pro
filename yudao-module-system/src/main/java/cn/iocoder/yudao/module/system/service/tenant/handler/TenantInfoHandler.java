package cn.iocoder.yudao.module.system.service.tenant.handler;

import cn.iocoder.yudao.module.system.dal.dataobject.tenant.TenantDO;

/**
 * 租戶資訊處理
 * 目的：儘量減少租戶邏輯耦合到系統中
 *
 * @author 芋道原始碼
 */
public interface TenantInfoHandler {

    /**
     * 基於傳入的租戶資訊，進行相關邏輯的執行
     * 例如說，建立使用者時，超過最大賬戶配額
     *
     * @param tenant 租戶資訊
     */
    void handle(TenantDO tenant);

}
