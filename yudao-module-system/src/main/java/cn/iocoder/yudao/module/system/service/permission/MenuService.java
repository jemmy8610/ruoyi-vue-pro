package cn.iocoder.yudao.module.system.service.permission;

import cn.iocoder.yudao.module.system.controller.admin.permission.vo.menu.MenuListReqVO;
import cn.iocoder.yudao.module.system.controller.admin.permission.vo.menu.MenuSaveVO;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.MenuDO;

import java.util.Collection;
import java.util.List;

/**
 * 選單 Service 介面
 *
 * @author 芋道原始碼
 */
public interface MenuService {

    /**
     * 建立選單
     *
     * @param createReqVO 選單資訊
     * @return 建立出來的選單編號
     */
    Long createMenu(MenuSaveVO createReqVO);

    /**
     * 更新選單
     *
     * @param updateReqVO 選單資訊
     */
    void updateMenu(MenuSaveVO updateReqVO);

    /**
     * 刪除選單
     *
     * @param id 選單編號
     */
    void deleteMenu(Long id);

    /**
     * 批次刪除選單
     *
     * @param ids 選單編號陣列
     */
    void deleteMenuList(List<Long> ids);

    /**
     * 獲得所有選單列表
     *
     * @return 選單列表
     */
    List<MenuDO> getMenuList();

    /**
     * 基於租戶，篩選選單列表
     * 超級管理員或當前租戶為系統租戶時，不按租戶套餐過濾
     *
     * @param reqVO 篩選條件請求 VO
     * @return 選單列表
     */
    List<MenuDO> getMenuListByTenant(MenuListReqVO reqVO);

    /**
     * 過濾掉關閉的選單及其子選單
     *
     * @param list 選單列表
     * @return 過濾後的選單列表
     */
    List<MenuDO> filterDisableMenus(List<MenuDO> list);

    /**
     * 篩選選單列表
     *
     * @param reqVO 篩選條件請求 VO
     * @return 選單列表
     */
    List<MenuDO> getMenuList(MenuListReqVO reqVO);

    /**
     * 獲得許可權對應的選單編號陣列
     *
     * @param permission 許可權標識
     * @return 陣列
     */
    List<Long> getMenuIdListByPermissionFromCache(String permission);

    /**
     * 獲得選單
     *
     * @param id 選單編號
     * @return 選單
     */
    MenuDO getMenu(Long id);

    /**
     * 獲得選單陣列
     *
     * @param ids 選單編號陣列
     * @return 選單陣列
     */
    List<MenuDO> getMenuList(Collection<Long> ids);

}
