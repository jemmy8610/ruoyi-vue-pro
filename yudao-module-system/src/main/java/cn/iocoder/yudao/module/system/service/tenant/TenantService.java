package cn.iocoder.yudao.module.system.service.tenant;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.module.system.controller.admin.tenant.vo.tenant.TenantPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.tenant.vo.tenant.TenantSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.tenant.TenantDO;
import cn.iocoder.yudao.module.system.service.tenant.handler.TenantInfoHandler;
import cn.iocoder.yudao.module.system.service.tenant.handler.TenantMenuHandler;
import jakarta.validation.Valid;

import java.util.List;
import java.util.Set;

/**
 * 租戶 Service 介面
 *
 * @author 芋道原始碼
 */
public interface TenantService {

    /**
     * 建立租戶
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createTenant(@Valid TenantSaveReqVO createReqVO);

    /**
     * 更新租戶
     *
     * @param updateReqVO 更新資訊
     */
    void updateTenant(@Valid TenantSaveReqVO updateReqVO);

    /**
     * 更新租戶的角色選單
     *
     * @param tenantId 租戶編號
     * @param menuIds  選單編號陣列
     */
    void updateTenantRoleMenu(Long tenantId, Set<Long> menuIds);

    /**
     * 刪除租戶
     *
     * @param id 編號
     */
    void deleteTenant(Long id);

    /**
     * 批次刪除租戶
     *
     * @param ids 編號陣列
     */
    void deleteTenantList(List<Long> ids);

    /**
     * 獲得租戶
     *
     * @param id 編號
     * @return 租戶
     */
    TenantDO getTenant(Long id);

    /**
     * 獲得租戶分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 租戶分頁
     */
    PageResult<TenantDO> getTenantPage(TenantPageReqVO pageReqVO);

    /**
     * 獲得名字對應的租戶
     *
     * @param name 租戶名
     * @return 租戶
     */
    TenantDO getTenantByName(String name);

    /**
     * 獲得域名對應的租戶
     *
     * @param website 域名
     * @return 租戶
     */
    TenantDO getTenantByWebsite(String website);

    /**
     * 獲得使用指定套餐的租戶數量
     *
     * @param packageId 租戶套餐編號
     * @return 租戶數量
     */
    Long getTenantCountByPackageId(Long packageId);

    /**
     * 獲得使用指定套餐的租戶陣列
     *
     * @param packageId 租戶套餐編號
     * @return 租戶陣列
     */
    List<TenantDO> getTenantListByPackageId(Long packageId);

    /**
     * 獲得指定狀態的租戶列表
     *
     * @param status 狀態
     * @return 租戶列表
     */
    List<TenantDO> getTenantListByStatus(Integer status);

    /**
     * 進行租戶的資訊處理邏輯
     * 其中，租戶編號從 {@link TenantContextHolder} 上下文中取得
     *
     * @param handler 處理器
     */
    void handleTenantInfo(TenantInfoHandler handler);

    /**
     * 進行租戶的選單處理邏輯
     * 其中，租戶編號從 {@link TenantContextHolder} 上下文中取得
     *
     * @param handler 處理器
     */
    void handleTenantMenu(TenantMenuHandler handler);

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
