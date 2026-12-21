package cn.iocoder.yudao.module.system.service.tenant;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.tenant.vo.packages.TenantPackagePageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.tenant.vo.packages.TenantPackageSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.tenant.TenantPackageDO;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 租戶套餐 Service 介面
 *
 * @author 芋道原始碼
 */
public interface TenantPackageService {

    /**
     * 建立租戶套餐
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createTenantPackage(@Valid TenantPackageSaveReqVO createReqVO);

    /**
     * 更新租戶套餐
     *
     * @param updateReqVO 更新資訊
     */
    void updateTenantPackage(@Valid TenantPackageSaveReqVO updateReqVO);

    /**
     * 刪除租戶套餐
     *
     * @param id 編號
     */
    void deleteTenantPackage(Long id);

    /**
     * 批次刪除租戶套餐
     *
     * @param ids 編號陣列
     */
    void deleteTenantPackageList(List<Long> ids);

    /**
     * 獲得租戶套餐
     *
     * @param id 編號
     * @return 租戶套餐
     */
    TenantPackageDO getTenantPackage(Long id);

    /**
     * 獲得租戶套餐分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 租戶套餐分頁
     */
    PageResult<TenantPackageDO> getTenantPackagePage(TenantPackagePageReqVO pageReqVO);

    /**
     * 校驗租戶套餐
     *
     * @param id 編號
     * @return 租戶套餐
     */
    TenantPackageDO validateTenantPackage(Long id);

    /**
     * 獲得指定狀態的租戶套餐列表
     *
     * @param status 狀態
     * @return 租戶套餐
     */
    List<TenantPackageDO> getTenantPackageListByStatus(Integer status);

}
