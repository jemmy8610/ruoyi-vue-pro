package cn.iocoder.yudao.module.system.service.tenant.handler;

import java.util.Set;

/**
 * 租戶選單處理
 * 目的：儘量減少租戶邏輯耦合到系統中
 *
 * @author 芋道原始碼
 */
public interface TenantMenuHandler {

    /**
     * 基於傳入的租戶選單【全】列表，進行相關邏輯的執行
     * 例如說，返回可分配選單的時候，可以移除多餘的
     *
     * @param menuIds 選單列表
     */
    void handle(Set<Long> menuIds);

}
