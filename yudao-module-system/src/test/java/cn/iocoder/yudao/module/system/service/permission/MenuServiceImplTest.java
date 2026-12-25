package cn.iocoder.yudao.module.system.service.permission;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.security.core.LoginUser;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.system.controller.admin.permission.vo.menu.MenuListReqVO;
import cn.iocoder.yudao.module.system.controller.admin.permission.vo.menu.MenuSaveVO;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.MenuDO;
import cn.iocoder.yudao.module.system.dal.mysql.permission.MenuMapper;
import cn.iocoder.yudao.module.system.enums.permission.MenuTypeEnum;
import cn.iocoder.yudao.module.system.enums.permission.RoleCodeEnum;
import cn.iocoder.yudao.module.system.service.tenant.TenantService;
import cn.iocoder.yudao.module.system.service.tenant.handler.TenantMenuHandler;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.*;

import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertMap;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertSet;
import static cn.iocoder.yudao.framework.common.util.collection.SetUtils.asSet;
import static cn.iocoder.yudao.framework.common.util.object.ObjectUtils.cloneIgnoreId;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.*;
import static cn.iocoder.yudao.module.system.dal.dataobject.permission.MenuDO.ID_ROOT;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@Import(MenuServiceImpl.class)
public class MenuServiceImplTest extends BaseDbUnitTest {

    @Resource
    private MenuServiceImpl menuService;

    @MockitoSpyBean
    private MenuMapper menuMapper;

    @MockitoBean
    private PermissionService permissionService;
    @MockitoBean
    private TenantService tenantService;

    @AfterEach
    public void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    public void testCreateMenu_success() {
        // mock 資料（構造父選單）
        MenuDO menuDO = buildMenuDO(MenuTypeEnum.MENU,
                "parent", 0L);
        menuMapper.insert(menuDO);
        Long parentId = menuDO.getId();
        // 準備引數
        MenuSaveVO reqVO = randomPojo(MenuSaveVO.class, o -> {
            o.setParentId(parentId);
            o.setName("testSonName");
            o.setType(MenuTypeEnum.MENU.getType());
        }).setId(null); // 防止 id 被賦值
        Long menuId = menuService.createMenu(reqVO);

        // 驗證記錄的屬性是否正確
        MenuDO dbMenu = menuMapper.selectById(menuId);
        assertPojoEquals(reqVO, dbMenu, "id");
    }

    @Test
    public void testUpdateMenu_success() {
        // mock 資料（構造父子選單）
        MenuDO sonMenuDO = createParentAndSonMenu();
        Long sonId = sonMenuDO.getId();
        // 準備引數
        MenuSaveVO reqVO = randomPojo(MenuSaveVO.class, o -> {
            o.setId(sonId);
            o.setName("testSonName"); // 修改名字
            o.setParentId(sonMenuDO.getParentId());
            o.setType(MenuTypeEnum.MENU.getType());
        });

        // 呼叫
        menuService.updateMenu(reqVO);
        // 驗證記錄的屬性是否正確
        MenuDO dbMenu = menuMapper.selectById(sonId);
        assertPojoEquals(reqVO, dbMenu);
    }

    @Test
    public void testUpdateMenu_sonIdNotExist() {
        // 準備引數
        MenuSaveVO reqVO = randomPojo(MenuSaveVO.class);
        // 呼叫，並斷言異常
        assertServiceException(() -> menuService.updateMenu(reqVO), MENU_NOT_EXISTS);
    }

    @Test
    public void testDeleteMenu_success() {
        // mock 資料
        MenuDO menuDO = randomPojo(MenuDO.class);
        menuMapper.insert(menuDO);
        // 準備引數
        Long id = menuDO.getId();

        // 呼叫
        menuService.deleteMenu(id);
        // 斷言
        MenuDO dbMenuDO = menuMapper.selectById(id);
        assertNull(dbMenuDO);
        verify(permissionService).processMenuDeleted(id);
    }

    @Test
    public void testDeleteMenu_menuNotExist() {
        assertServiceException(() -> menuService.deleteMenu(randomLongId()),
                MENU_NOT_EXISTS);
    }

    @Test
    public void testDeleteMenu_existChildren() {
        // mock 資料（構造父子選單）
        MenuDO sonMenu = createParentAndSonMenu();
        // 準備引數
        Long parentId = sonMenu.getParentId();

        // 呼叫並斷言異常
        assertServiceException(() -> menuService.deleteMenu(parentId), MENU_EXISTS_CHILDREN);
    }

    @Test
    public void testGetMenuList_all() {
        // mock 資料
        MenuDO menu100 = randomPojo(MenuDO.class);
        menuMapper.insert(menu100);
        MenuDO menu101 = randomPojo(MenuDO.class);
        menuMapper.insert(menu101);

        // 呼叫
        List<MenuDO> list = menuService.getMenuList();
        // 斷言：列表查詢沒有排序，按編號匹配後比較
        assertEquals(2, list.size());
        Map<Long, MenuDO> menuMap = convertMap(list, MenuDO::getId);
        assertPojoEquals(menu100, menuMap.get(menu100.getId()));
        assertPojoEquals(menu101, menuMap.get(menu101.getId()));
    }

    @Test
    public void testGetMenuList() {
        // 準備引數
        MenuListReqVO reqVO = new MenuListReqVO().setName("芋").setStatus(CommonStatusEnum.ENABLE.getStatus());
        // mock 資料
        MenuDO menuDO = randomPojo(MenuDO.class, o -> o.setName("芋艿").setStatus(CommonStatusEnum.ENABLE.getStatus()));
        menuMapper.insert(menuDO);
        // 測試 status 不匹配
        menuMapper.insert(cloneIgnoreId(menuDO, o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus())));
        // 測試 name 不匹配
        menuMapper.insert(cloneIgnoreId(menuDO, o -> o.setName("艿")));

        // 呼叫
        List<MenuDO> result = menuService.getMenuList(reqVO);
        // 斷言
        assertEquals(1, result.size());
        assertPojoEquals(menuDO, result.get(0));
    }

    @Test
    public void testGetMenuListByTenant() {
        // 準備引數
        MenuListReqVO reqVO = new MenuListReqVO().setStatus(CommonStatusEnum.ENABLE.getStatus());
        // mock 資料
        MenuDO menu100 = randomPojo(MenuDO.class, o -> o.setId(100L).setStatus(CommonStatusEnum.ENABLE.getStatus()));
        menuMapper.insert(menu100);
        MenuDO menu101 = randomPojo(MenuDO.class, o -> o.setId(101L).setStatus(CommonStatusEnum.DISABLE.getStatus()));
        menuMapper.insert(menu101);
        MenuDO menu102 = randomPojo(MenuDO.class, o -> o.setId(102L).setStatus(CommonStatusEnum.ENABLE.getStatus()));
        menuMapper.insert(menu102);
        // mock 過濾選單
        Set<Long> menuIds = asSet(100L, 101L);
        doNothing().when(tenantService).handleTenantMenu(argThat(handler -> {
            handler.handle(menuIds);
            return true;
        }));

        // 呼叫
        List<MenuDO> result = menuService.getMenuListByTenant(reqVO);
        // 斷言
        assertEquals(1, result.size());
        assertPojoEquals(menu100, result.get(0));
    }

    @Test
    public void testGetMenuListByTenant_tenantDisable() {
        // 準備引數
        MenuListReqVO reqVO = new MenuListReqVO().setStatus(CommonStatusEnum.ENABLE.getStatus());
        // mock 資料
        MenuDO menu100 = randomPojo(MenuDO.class, o -> o.setId(100L).setStatus(CommonStatusEnum.ENABLE.getStatus()));
        menuMapper.insert(menu100);
        MenuDO menu101 = randomPojo(MenuDO.class, o -> o.setId(101L).setStatus(CommonStatusEnum.ENABLE.getStatus()));
        menuMapper.insert(menu101);
        // mock 禁用多租戶：TenantService 不執行過濾處理器
        doNothing().when(tenantService).handleTenantMenu(any());

        // 呼叫
        List<MenuDO> result = menuService.getMenuListByTenant(reqVO);
        // 斷言：返回全部選單
        assertEquals(asSet(100L, 101L), convertSet(result, MenuDO::getId));
    }

    @Test
    public void testGetMenuListByTenant_systemTenant() {
        // 準備引數
        MenuListReqVO reqVO = new MenuListReqVO();
        // mock 資料
        MenuDO menu100 = randomPojo(MenuDO.class, o -> o.setId(100L).setStatus(CommonStatusEnum.ENABLE.getStatus()));
        menuMapper.insert(menu100);
        MenuDO menu101 = randomPojo(MenuDO.class, o -> o.setId(101L).setStatus(CommonStatusEnum.ENABLE.getStatus()));
        menuMapper.insert(menu101);
        // mock 系統租戶：處理器得到全量選單編號
        doNothing().when(tenantService).handleTenantMenu(argThat(handler -> {
            handler.handle(asSet(100L, 101L));
            return true;
        }));

        // 呼叫
        List<MenuDO> result = menuService.getMenuListByTenant(reqVO);
        // 斷言：返回全部選單
        assertEquals(asSet(100L, 101L), convertSet(result, MenuDO::getId));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    public void testGetMenuListByTenant_visitTenant(boolean superAdmin) {
        // mock 資料：訪問租戶的套餐只開通選單 100
        int status = CommonStatusEnum.ENABLE.getStatus();
        menuMapper.insert(randomPojo(MenuDO.class, o -> o.setId(100L).setStatus(status)));
        menuMapper.insert(randomPojo(MenuDO.class, o -> o.setId(101L).setStatus(status)));
        menuMapper.insert(randomPojo(MenuDO.class,
                o -> o.setId(102L).setStatus(CommonStatusEnum.DISABLE.getStatus())));
        doAnswer(invocation -> {
            assertEquals(121L, TenantContextHolder.getTenantId());
            invocation.<TenantMenuHandler>getArgument(0).handle(asSet(100L));
            return null;
        }).when(tenantService).handleTenantMenu(any());
        // mock 方法：在登入租戶查詢使用者角色
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(10L).setTenantId(1L).setVisitTenantId(121L),
                new MockHttpServletRequest());
        when(permissionService.hasAnyRoles(10L, RoleCodeEnum.SUPER_ADMIN.getCode())).thenAnswer(invocation -> {
            assertEquals(1L, TenantContextHolder.getTenantId());
            return superAdmin;
        });
        MenuListReqVO reqVO = new MenuListReqVO().setStatus(status);

        // 呼叫
        TenantUtils.execute(121L, () -> {
            List<MenuDO> result = menuService.getMenuListByTenant(reqVO);
            // 斷言：超管跳過套餐過濾，兩個場景都保留狀態篩選和訪問租戶上下文
            assertEquals(superAdmin ? asSet(100L, 101L) : asSet(100L), convertSet(result, MenuDO::getId));
            assertEquals(121L, TenantContextHolder.getTenantId());
        });
        verify(permissionService).hasAnyRoles(10L, RoleCodeEnum.SUPER_ADMIN.getCode());
    }

    @Test
    public void testGetMenuIdListByPermissionFromCache() {
        // mock 資料
        MenuDO menu100 = randomPojo(MenuDO.class);
        menuMapper.insert(menu100);
        MenuDO menu101 = randomPojo(MenuDO.class);
        menuMapper.insert(menu101);
        // 準備引數
        String permission = menu100.getPermission();

        // 呼叫
        List<Long> ids = menuService.getMenuIdListByPermissionFromCache(permission);
        // 斷言
        assertEquals(1, ids.size());
        assertEquals(menu100.getId(), ids.get(0));
    }

    @Test
    public void testGetMenuList_ids() {
        // mock 資料
        MenuDO menu100 = randomPojo(MenuDO.class);
        menuMapper.insert(menu100);
        MenuDO menu101 = randomPojo(MenuDO.class);
        menuMapper.insert(menu101);
        // 準備引數
        Collection<Long> ids = Collections.singleton(menu100.getId());

        // 呼叫
        List<MenuDO> list = menuService.getMenuList(ids);
        // 斷言
        assertEquals(1, list.size());
        assertPojoEquals(menu100, list.get(0));
    }

    @Test
    public void testGetMenuList_idsEmpty() {
        // 呼叫，並斷言
        assertTrue(menuService.getMenuList((Collection<Long>) null).isEmpty());
        assertTrue(menuService.getMenuList(Collections.<Long>emptyList()).isEmpty());
        // 斷言：不查詢資料庫
        verify(menuMapper, never()).selectByIds(anyCollection());
    }

    @Test
    public void testGetMenuList_idsMoreThanBatchSize() {
        // mock 資料（1001 個選單，超過 Oracle IN 的 1000 個限制）
        Set<Long> menuIds = new HashSet<>();
        for (int i = 0; i < 1001; i++) {
            MenuDO menu = buildMenuDO(MenuTypeEnum.MENU, "menu" + i, ID_ROOT);
            menuMapper.insert(menu);
            menuIds.add(menu.getId());
        }
        // mock 資料（已刪除的選單）
        MenuDO deletedMenu = buildMenuDO(MenuTypeEnum.MENU, "deleted", ID_ROOT);
        menuMapper.insert(deletedMenu);
        menuMapper.deleteById(deletedMenu.getId());
        // 準備引數（包含重複、不存在、已刪除的編號）
        List<Long> ids = new ArrayList<>(menuIds);
        ids.add(ids.get(0));
        ids.add(Long.MAX_VALUE);
        ids.add(deletedMenu.getId());

        // 呼叫
        List<MenuDO> list = menuService.getMenuList(ids);
        // 斷言：結果完整，且不重複
        assertEquals(1001, list.size());
        assertEquals(menuIds, convertSet(list, MenuDO::getId));
        // 斷言：每批 IN 不超過 1000 個（Oracle 限制）
        ArgumentCaptor<Collection<Long>> batchIdsCaptor = ArgumentCaptor.forClass(Collection.class);
        verify(menuMapper, atLeastOnce()).selectByIds(batchIdsCaptor.capture());
        for (Collection<Long> batchIds : batchIdsCaptor.getAllValues()) {
            assertTrue(batchIds.size() <= 1000);
        }
    }

    @Test
    public void testGetMenu() {
        // mock 資料
        MenuDO menu = randomPojo(MenuDO.class);
        menuMapper.insert(menu);
        // 準備引數
        Long id = menu.getId();

        // 呼叫
        MenuDO dbMenu = menuService.getMenu(id);
        // 斷言
        assertPojoEquals(menu, dbMenu);
    }

    @Test
    public void testValidateParentMenu_success() {
        // mock 資料
        MenuDO menuDO = buildMenuDO(MenuTypeEnum.MENU, "parent", 0L);
        menuMapper.insert(menuDO);
        // 準備引數
        Long parentId = menuDO.getId();

        // 呼叫，無需斷言
        menuService.validateParentMenu(parentId, null);
    }

    @Test
    public void testValidateParentMenu_canNotSetSelfToBeParent() {
        // 呼叫，並斷言異常
        assertServiceException(() -> menuService.validateParentMenu(1L, 1L),
                MENU_PARENT_ERROR);
    }

    @Test
    public void testValidateParentMenu_parentNotExist() {
        // 呼叫，並斷言異常
        assertServiceException(() -> menuService.validateParentMenu(randomLongId(), null),
                MENU_PARENT_NOT_EXISTS);
    }

    @Test
    public void testValidateParentMenu_parentTypeError() {
        // mock 資料
        MenuDO menuDO = buildMenuDO(MenuTypeEnum.BUTTON, "parent", 0L);
        menuMapper.insert(menuDO);
        // 準備引數
        Long parentId = menuDO.getId();

        // 呼叫，並斷言異常
        assertServiceException(() -> menuService.validateParentMenu(parentId, null),
                MENU_PARENT_NOT_DIR_OR_MENU);
    }

    @Test
    public void testValidateMenu_Name_success() {
        // mock 父子選單
        MenuDO sonMenu = createParentAndSonMenu();
        // 準備引數
        Long parentId = sonMenu.getParentId();
        Long otherSonMenuId = randomLongId();
        String otherSonMenuName = randomString();

        // 呼叫，無需斷言
        menuService.validateMenuName(parentId, otherSonMenuName, otherSonMenuId);
    }

    @Test
    public void testValidateMenu_sonMenuNameNameDuplicate() {
        // mock 父子選單
        MenuDO sonMenu = createParentAndSonMenu();
        // 準備引數
        Long parentId = sonMenu.getParentId();
        Long otherSonMenuId = randomLongId();
        String otherSonMenuName = sonMenu.getName(); //相同名稱

        // 呼叫，並斷言異常
        assertServiceException(() -> menuService.validateMenuName(parentId, otherSonMenuName, otherSonMenuId),
                MENU_NAME_DUPLICATE);
    }

    // ====================== 初始化方法 ======================

    /**
     * 插入父子選單，返回子選單
     *
     * @return 子選單
     */
    private MenuDO createParentAndSonMenu() {
        // 構造父子選單
        MenuDO parentMenuDO = buildMenuDO(MenuTypeEnum.MENU, "parent", ID_ROOT);
        menuMapper.insert(parentMenuDO);
        // 構建子選單
        MenuDO sonMenuDO = buildMenuDO(MenuTypeEnum.MENU, "testSonName",
                parentMenuDO.getParentId());
        menuMapper.insert(sonMenuDO);
        return sonMenuDO;
    }

    private MenuDO buildMenuDO(MenuTypeEnum type, String name, Long parentId) {
        return buildMenuDO(type, name, parentId, randomCommonStatus());
    }

    private MenuDO buildMenuDO(MenuTypeEnum type, String name, Long parentId, Integer status) {
        return randomPojo(MenuDO.class, o -> o.setId(null).setName(name).setParentId(parentId)
                .setType(type.getType()).setStatus(status));
    }

}
