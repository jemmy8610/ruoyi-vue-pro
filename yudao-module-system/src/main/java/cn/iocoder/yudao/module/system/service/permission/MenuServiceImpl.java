package cn.iocoder.yudao.module.system.service.permission;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.common.util.object.ObjectUtils;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.system.controller.admin.permission.vo.menu.MenuListReqVO;
import cn.iocoder.yudao.module.system.controller.admin.permission.vo.menu.MenuSaveVO;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.MenuDO;
import cn.iocoder.yudao.module.system.dal.mysql.permission.MenuMapper;
import cn.iocoder.yudao.module.system.dal.redis.RedisKeyConstants;
import cn.iocoder.yudao.module.system.enums.permission.MenuTypeEnum;
import cn.iocoder.yudao.module.system.enums.permission.RoleCodeEnum;
import cn.iocoder.yudao.module.system.service.tenant.TenantService;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.Lists;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertMap;
import static cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils.getLoginUser;
import static cn.iocoder.yudao.module.system.dal.dataobject.permission.MenuDO.ID_ROOT;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.*;

/**
 * 選單 Service 實現
 *
 * @author 芋道原始碼
 */
@Service
@Slf4j
public class MenuServiceImpl implements MenuService {

    @Resource
    private MenuMapper menuMapper;

    @Resource
    private PermissionService permissionService;
    @Resource
    @Lazy // 延遲，避免迴圈依賴報錯
    private TenantService tenantService;

    @Override
    @CacheEvict(value = RedisKeyConstants.PERMISSION_MENU_ID_LIST, key = "#createReqVO.permission",
            condition = "#createReqVO.permission != null")
    public Long createMenu(MenuSaveVO createReqVO) {
        // 校驗父選單存在
        validateParentMenu(createReqVO.getParentId(), null);
        // 校驗選單（自己）
        validateMenuName(createReqVO.getParentId(), createReqVO.getName(), null);
        validateMenuComponentName(createReqVO.getComponentName(), null);

        // 插入資料庫
        MenuDO menu = BeanUtils.toBean(createReqVO, MenuDO.class);
        initMenuProperty(menu);
        menuMapper.insert(menu);
        // 返回
        return menu.getId();
    }

    @Override
    @CacheEvict(value = RedisKeyConstants.PERMISSION_MENU_ID_LIST,
            allEntries = true) // allEntries 清空所有快取，因為 permission 如果變更，涉及到新老兩個 permission。直接清理，簡單有效
    public void updateMenu(MenuSaveVO updateReqVO) {
        // 校驗更新的選單是否存在
        if (menuMapper.selectById(updateReqVO.getId()) == null) {
            throw exception(MENU_NOT_EXISTS);
        }
        // 校驗父選單存在
        validateParentMenu(updateReqVO.getParentId(), updateReqVO.getId());
        // 校驗選單（自己）
        validateMenuName(updateReqVO.getParentId(), updateReqVO.getName(), updateReqVO.getId());
        validateMenuComponentName(updateReqVO.getComponentName(), updateReqVO.getId());

        // 更新到資料庫
        MenuDO updateObj = BeanUtils.toBean(updateReqVO, MenuDO.class);
        initMenuProperty(updateObj);
        menuMapper.updateById(updateObj);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = RedisKeyConstants.PERMISSION_MENU_ID_LIST,
            allEntries = true) // allEntries 清空所有快取，因為此時不知道 id 對應的 permission 是多少。直接清理，簡單有效
    public void deleteMenu(Long id) {
        // 校驗是否還有子選單
        if (menuMapper.selectCountByParentId(id) > 0) {
            throw exception(MENU_EXISTS_CHILDREN);
        }
        // 校驗刪除的選單是否存在
        if (menuMapper.selectById(id) == null) {
            throw exception(MENU_NOT_EXISTS);
        }
        // 標記刪除
        menuMapper.deleteById(id);
        // 刪除授予給角色的許可權
        permissionService.processMenuDeleted(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = RedisKeyConstants.PERMISSION_MENU_ID_LIST,
            allEntries = true) // allEntries 清空所有快取，因為 Spring Cache 不支援按照 ids 批次刪除
    public void deleteMenuList(List<Long> ids) {
        // 校驗是否還有子選單
        ids.forEach(id -> {
            if (menuMapper.selectCountByParentId(id) > 0) {
                throw exception(MENU_EXISTS_CHILDREN);
            }
        });

        // 標記刪除
        menuMapper.deleteByIds(ids);
        // 刪除授予給角色的許可權
        ids.forEach(id -> permissionService.processMenuDeleted(id));
    }

    @Override
    public List<MenuDO> getMenuList() {
        return menuMapper.selectList();
    }

    @Override
    public List<MenuDO> getMenuListByTenant(MenuListReqVO reqVO) {
        List<MenuDO> menus = getMenuList(reqVO);
        // 在登入租戶校驗超管角色，切換租戶後也能檢視全部選單
        LoginUser loginUser = getLoginUser();
        if (loginUser != null && loginUser.getTenantId() != null
                && TenantUtils.execute(loginUser.getTenantId(),
                () -> permissionService.hasAnyRoles(loginUser.getId(), RoleCodeEnum.SUPER_ADMIN.getCode()))) {
            return menus;
        }
        // 開啟多租戶的情況下，需要過濾掉未開通的選單
        tenantService.handleTenantMenu(menuIds -> menus.removeIf(menu -> !CollUtil.contains(menuIds, menu.getId())));
        return menus;
    }

    @Override
    public List<MenuDO> filterDisableMenus(List<MenuDO> menuList) {
        if (CollUtil.isEmpty(menuList)){
            return Collections.emptyList();
        }
        Map<Long, MenuDO> menuMap = convertMap(menuList, MenuDO::getId);

        // 遍歷 menu 選單，查詢不是禁用的選單，新增到 enabledMenus 結果
        List<MenuDO> enabledMenus = new ArrayList<>();
        Set<Long> disabledMenuCache = new HashSet<>(); // 存下遞迴搜尋過被禁用的選單，防止重複的搜尋
        for (MenuDO menu : menuList) {
            if (isMenuDisabled(menu, menuMap, disabledMenuCache)) {
                continue;
            }
            enabledMenus.add(menu);
        }
        return enabledMenus;
    }

    /**
     * 判斷選單是否不可用：自身禁用、任一祖先禁用，或父選單不在 menuMap 中，都視為不可用
     *
     * @param node 選單
     * @param menuMap 本次參與過濾的選單，按編號索引
     * @param disabledMenuCache 已判定為不可用的選單編號，遞迴時寫入，供後續選單直接複用結果
     * @return 是否不可用
     */
    private boolean isMenuDisabled(MenuDO node, Map<Long, MenuDO> menuMap, Set<Long> disabledMenuCache) {
        // 如果已經判定是禁用的節點，直接結束
        if (disabledMenuCache.contains(node.getId())) {
            return true;
        }

        // 1. 先判斷自身是否禁用
        if (CommonStatusEnum.isDisable(node.getStatus())) {
            disabledMenuCache.add(node.getId());
            return true;
        }

        // 2. 遍歷到 parentId 為根節點，則無需判斷
        Long parentId = node.getParentId();
        if (ObjUtil.equals(parentId, ID_ROOT)) {
            return false;
        }

        // 3. 繼續遍歷 parent 節點
        MenuDO parent = menuMap.get(parentId);
        if (parent == null || isMenuDisabled(parent, menuMap, disabledMenuCache)) {
            disabledMenuCache.add(node.getId());
            return true;
        }
        return false;
    }

    @Override
    public List<MenuDO> getMenuList(MenuListReqVO reqVO) {
        return menuMapper.selectList(reqVO);
    }

    @Override
    @Cacheable(value = RedisKeyConstants.PERMISSION_MENU_ID_LIST, key = "#permission")
    public List<Long> getMenuIdListByPermissionFromCache(String permission) {
        List<MenuDO> menus = menuMapper.selectListByPermission(permission);
        return convertList(menus, MenuDO::getId);
    }

    @Override
    public MenuDO getMenu(Long id) {
        return menuMapper.selectById(id);
    }

    @Override
    public List<MenuDO> getMenuList(Collection<Long> ids) {
        // 當 ids 為空時，返回一個空的例項物件
        if (CollUtil.isEmpty(ids)) {
            return Lists.newArrayList();
        }
        // 分批查詢，避免 Oracle 等資料庫 IN 超過 1000 個時報錯（ORA-01795），例如說超級管理員擁有全部選單。相關案例：https://t.zsxq.com/tbf3q
        // 先去重，避免同一編號落在不同批次後被重複返回
        List<MenuDO> menus = new ArrayList<>(ids.size());
        CollUtil.split(new LinkedHashSet<>(ids), 1000).forEach(batchIds -> menus.addAll(menuMapper.selectByIds(batchIds)));
        return menus;
    }

    /**
     * 校驗父選單是否合法
     * <p>
     * 1. 不能設定自己為父選單
     * 2. 父選單不存在
     * 3. 父選單必須是 {@link MenuTypeEnum#MENU} 選單型別
     *
     * @param parentId 父選單編號
     * @param childId  當前選單編號
     */
    @VisibleForTesting
    void validateParentMenu(Long parentId, Long childId) {
        if (parentId == null || ID_ROOT.equals(parentId)) {
            return;
        }
        // 不能設定自己為父選單
        if (parentId.equals(childId)) {
            throw exception(MENU_PARENT_ERROR);
        }
        MenuDO menu = menuMapper.selectById(parentId);
        // 父選單不存在
        if (menu == null) {
            throw exception(MENU_PARENT_NOT_EXISTS);
        }
        // 父選單必須是目錄或者選單型別
        if (ObjectUtils.notEqualsAny(menu.getType(), MenuTypeEnum.DIR.getType(), MenuTypeEnum.MENU.getType())) {
            throw exception(MENU_PARENT_NOT_DIR_OR_MENU);
        }
    }

    /**
     * 校驗選單是否合法
     * <p>
     * 1. 校驗相同父選單編號下，是否存在相同的選單名
     *
     * @param name     選單名字
     * @param parentId 父選單編號
     * @param id       選單編號
     */
    @VisibleForTesting
    void validateMenuName(Long parentId, String name, Long id) {
        MenuDO menu = menuMapper.selectByParentIdAndName(parentId, name);
        if (menu == null) {
            return;
        }
        // 如果 id 為空，說明不用比較是否為相同 id 的選單
        if (id == null) {
            throw exception(MENU_NAME_DUPLICATE);
        }
        if (!menu.getId().equals(id)) {
            throw exception(MENU_NAME_DUPLICATE);
        }
    }

    /**
     * 校驗選單元件名是否合法
     *
     * @param componentName 元件名
     * @param id            選單編號
     */
    @VisibleForTesting
    void validateMenuComponentName(String componentName, Long id) {
        if (StrUtil.isBlank(componentName)) {
            return;
        }
        MenuDO menu = menuMapper.selectByComponentName(componentName);
        if (menu == null) {
            return;
        }
        // 如果 id 為空，說明不用比較是否為相同 id 的選單
        if (id == null) {
            throw exception(MENU_COMPONENT_NAME_DUPLICATE);
        }
        if (!menu.getId().equals(id)) {
            throw exception(MENU_COMPONENT_NAME_DUPLICATE);
        }
    }

    /**
     * 初始化選單的通用屬性。
     * <p>
     * 例如說，只有目錄或者選單型別的選單，才設定 icon
     *
     * @param menu 選單
     */
    private void initMenuProperty(MenuDO menu) {
        // 選單為按鈕型別時，無需 component、icon、path 屬性，進行置空
        if (MenuTypeEnum.BUTTON.getType().equals(menu.getType())) {
            menu.setComponent("");
            menu.setComponentName("");
            menu.setIcon("");
            menu.setPath("");
        }
    }

}
