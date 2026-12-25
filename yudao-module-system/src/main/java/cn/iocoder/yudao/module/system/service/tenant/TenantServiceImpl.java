package cn.iocoder.yudao.module.system.service.tenant;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.collection.CollectionUtils;
import cn.iocoder.yudao.framework.common.util.date.DateUtils;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.datapermission.core.annotation.DataPermission;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.system.controller.admin.permission.vo.role.RoleSaveReqVO;
import cn.iocoder.yudao.module.system.controller.admin.tenant.vo.tenant.TenantPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.tenant.vo.tenant.TenantSaveReqVO;
import cn.iocoder.yudao.module.system.controller.admin.user.vo.user.UserSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.MenuDO;
import cn.iocoder.yudao.module.system.dal.dataobject.permission.RoleDO;
import cn.iocoder.yudao.module.system.dal.dataobject.tenant.TenantDO;
import cn.iocoder.yudao.module.system.dal.dataobject.tenant.TenantPackageDO;
import cn.iocoder.yudao.module.system.dal.mysql.tenant.TenantMapper;
import cn.iocoder.yudao.module.system.enums.permission.RoleCodeEnum;
import cn.iocoder.yudao.module.system.enums.permission.RoleTypeEnum;
import cn.iocoder.yudao.module.system.service.permission.MenuService;
import cn.iocoder.yudao.module.system.service.permission.PermissionService;
import cn.iocoder.yudao.module.system.service.permission.RoleService;
import cn.iocoder.yudao.module.system.service.tenant.handler.TenantInfoHandler;
import cn.iocoder.yudao.module.system.service.tenant.handler.TenantMenuHandler;
import cn.iocoder.yudao.module.system.service.user.AdminUserService;
import com.baomidou.dynamic.datasource.annotation.DSTransactional;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.util.List;
import java.util.Set;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.*;
import static java.util.Collections.singleton;

/**
 * 租戶 Service 實現類
 *
 * @author 芋道原始碼
 */
@Service
@Validated
@Slf4j
public class TenantServiceImpl implements TenantService {

    @Resource
    private TenantMapper tenantMapper;

    @Resource
    private TenantPackageService tenantPackageService;
    @Resource
    @Lazy // 延遲，避免迴圈依賴報錯
    private AdminUserService userService;
    @Resource
    private RoleService roleService;
    @Resource
    private MenuService menuService;
    @Resource
    private PermissionService permissionService;

    @Override
    public List<Long> getTenantIdList() {
        List<TenantDO> tenants = tenantMapper.selectList();
        return CollectionUtils.convertList(tenants, TenantDO::getId);
    }

    @Override
    public void validateTenant(Long id) {
        TenantDO tenant = getTenant(id);
        if (tenant == null) {
            throw exception(TENANT_NOT_EXISTS);
        }
        if (CommonStatusEnum.isDisable(tenant.getStatus())) {
            throw exception(TENANT_DISABLE, tenant.getName());
        }
        if (DateUtils.isExpired(tenant.getExpireTime())) {
            throw exception(TENANT_EXPIRE, tenant.getName());
        }
    }

    @Override
    @DSTransactional // 多資料來源，使用 @DSTransactional 保證本地事務，以及資料來源的切換
    @DataPermission(enable = false) // 參見 https://gitee.com/zhijiantianya/ruoyi-vue-pro/pulls/1154 說明
    public Long createTenant(TenantSaveReqVO createReqVO) {
        // 驗證租戶名稱是否重複
        validateTenantNameDuplicate(createReqVO.getName(), null);
        // 驗證租戶域名是否重複
        validateTenantWebsiteDuplicate(createReqVO.getWebsites(), null);
        // 驗證套餐被禁用
        TenantPackageDO tenantPackage = tenantPackageService.validateTenantPackage(createReqVO.getPackageId());

        // 建立租戶
        TenantDO tenant = BeanUtils.toBean(createReqVO, TenantDO.class);
        tenantMapper.insert(tenant);
        // 建立租戶的管理員
        TenantUtils.execute(tenant.getId(), () -> {
            // 建立角色
            Long roleId = createRole(tenantPackage);
            // 建立使用者，並分配角色
            Long userId = createUser(roleId, createReqVO);
            // 修改租戶的管理員
            tenantMapper.updateById(new TenantDO().setId(tenant.getId()).setContactUserId(userId));
        });
        return tenant.getId();
    }

    /**
     * 建立租戶管理員帳號，並分配租戶管理員角色；需要在新租戶的上下文中呼叫
     */
    private Long createUser(Long roleId, TenantSaveReqVO createReqVO) {
        // 建立使用者：只帶帳號、密碼，以及作為暱稱、手機號碼的聯絡人資訊，不復制租戶編號等其它欄位
        UserSaveReqVO userReqVO = new UserSaveReqVO()
                .setUsername(createReqVO.getUsername()).setPassword(createReqVO.getPassword())
                .setNickname(createReqVO.getContactName()).setMobile(createReqVO.getContactMobile());
        Long userId = userService.createUser(userReqVO);
        // 分配角色
        permissionService.assignUserRole(userId, singleton(roleId));
        return userId;
    }

    /**
     * 建立內建的租戶管理員角色，並授予租戶套餐的全部選單；需要在新租戶的上下文中呼叫
     */
    private Long createRole(TenantPackageDO tenantPackage) {
        // 建立角色
        RoleSaveReqVO reqVO = new RoleSaveReqVO();
        reqVO.setName(RoleCodeEnum.TENANT_ADMIN.getName()).setCode(RoleCodeEnum.TENANT_ADMIN.getCode())
                .setSort(0).setRemark("系統自動生成");
        Long roleId = roleService.createRole(reqVO, RoleTypeEnum.SYSTEM.getType());
        // 分配許可權
        permissionService.assignRoleMenu(roleId, tenantPackage.getMenuIds());
        return roleId;
    }

    @Override
    @DSTransactional // 多資料來源，使用 @DSTransactional 保證本地事務，以及資料來源的切換
    public void updateTenant(TenantSaveReqVO updateReqVO) {
        // 驗證存在
        TenantDO tenant = validateUpdateTenant(updateReqVO.getId());
        // 驗證租戶名稱是否重複
        validateTenantNameDuplicate(updateReqVO.getName(), updateReqVO.getId());
        // 驗證租戶域名是否重複
        validateTenantWebsiteDuplicate(updateReqVO.getWebsites(), updateReqVO.getId());
        // 驗證套餐被禁用
        TenantPackageDO tenantPackage = tenantPackageService.validateTenantPackage(updateReqVO.getPackageId());

        // 更新租戶
        TenantDO updateObj = BeanUtils.toBean(updateReqVO, TenantDO.class);
        tenantMapper.updateById(updateObj);
        // 如果套餐發生變化，則修改其角色的許可權
        if (ObjUtil.notEqual(tenant.getPackageId(), updateReqVO.getPackageId())) {
            updateTenantRoleMenu(tenant.getId(), tenantPackage.getMenuIds());
        }
    }

    private void validateTenantNameDuplicate(String name, Long id) {
        TenantDO tenant = tenantMapper.selectByName(name);
        if (tenant == null) {
            return;
        }
        // 如果 id 為空，說明不用比較是否為相同名字的租戶
        if (id == null) {
            throw exception(TENANT_NAME_DUPLICATE, name);
        }
        if (!tenant.getId().equals(id)) {
            throw exception(TENANT_NAME_DUPLICATE, name);
        }
    }

    /**
     * 驗證每個域名都沒有被其它租戶繫結
     *
     * @param websites 域名列表
     * @param excludeId 修改時傳目前租戶編號，排除其自身；新增時為 null
     */
    private void validateTenantWebsiteDuplicate(List<String> websites, Long excludeId) {
        if (CollUtil.isEmpty(websites)) {
            return;
        }
        websites.forEach(website -> {
            List<TenantDO> tenants = tenantMapper.selectListByWebsite(website);
            if (excludeId != null) {
                tenants.removeIf(tenant -> tenant.getId().equals(excludeId));
            }
            if (CollUtil.isNotEmpty(tenants)) {
                throw exception(TENANT_WEBSITE_DUPLICATE, website);
            }
        });
    }

    @Override
    @DSTransactional
    public void updateTenantRoleMenu(Long tenantId, Set<Long> menuIds) {
        TenantUtils.execute(tenantId, () -> {
            // 獲得所有角色
            List<RoleDO> roles = roleService.getRoleList();
            roles.forEach(role -> Assert.isTrue(tenantId.equals(role.getTenantId()), "角色({}/{}) 租戶不匹配",
                    role.getId(), role.getTenantId(), tenantId)); // 兜底驗證
            // 重新分配每個角色的許可權
            roles.forEach(role -> {
                // 如果是租戶管理員，重新分配其許可權為租戶套餐的許可權
                if (ObjUtil.equals(role.getCode(), RoleCodeEnum.TENANT_ADMIN.getCode())) {
                    permissionService.assignRoleMenu(role.getId(), menuIds);
                    log.info("[updateTenantRoleMenu][租戶管理員({}/{}) 的許可權修改為({})]", role.getId(), role.getTenantId(), menuIds);
                    return;
                }
                // 如果是其他角色，則去掉超過套餐的許可權
                Set<Long> roleMenuIds = permissionService.getMenuIdListByRoleId(role.getId());
                roleMenuIds = CollUtil.intersectionDistinct(roleMenuIds, menuIds);
                permissionService.assignRoleMenu(role.getId(), roleMenuIds);
                log.info("[updateTenantRoleMenu][角色({}/{}) 的許可權修改為({})]", role.getId(), role.getTenantId(), roleMenuIds);
            });
        });
    }

    @Override
    public void deleteTenant(Long id) {
        // 驗證存在
        validateUpdateTenant(id);
        // 刪除
        tenantMapper.deleteById(id);
    }

    @Override
    public void deleteTenantList(List<Long> ids) {
        // 1. 驗證存在
        ids.forEach(this::validateUpdateTenant);

        // 2. 批次刪除
        tenantMapper.deleteByIds(ids);
    }

    /**
     * 驗證租戶存在，且不是內建租戶，用於修改、刪除前的驗證
     *
     * @param id 租戶編號
     * @return 租戶
     */
    private TenantDO validateUpdateTenant(Long id) {
        TenantDO tenant = tenantMapper.selectById(id);
        if (tenant == null) {
            throw exception(TENANT_NOT_EXISTS);
        }
        // 內建租戶，不允許修改和刪除
        if (isSystemTenant(tenant)) {
            throw exception(TENANT_CAN_NOT_UPDATE_SYSTEM);
        }
        return tenant;
    }

    @Override
    public TenantDO getTenant(Long id) {
        return tenantMapper.selectById(id);
    }

    @Override
    public PageResult<TenantDO> getTenantPage(TenantPageReqVO pageReqVO) {
        return tenantMapper.selectPage(pageReqVO);
    }

    @Override
    public TenantDO getTenantByName(String name) {
        return tenantMapper.selectByName(name);
    }

    @Override
    public TenantDO getTenantByWebsite(String website) {
        List<TenantDO> tenants = tenantMapper.selectListByWebsite(website);
        return CollUtil.getFirst(tenants);
    }

    @Override
    public Long getTenantCountByPackageId(Long packageId) {
        return tenantMapper.selectCountByPackageId(packageId);
    }

    @Override
    public List<TenantDO> getTenantListByPackageId(Long packageId) {
        return tenantMapper.selectListByPackageId(packageId);
    }

    @Override
    public List<TenantDO> getTenantListByStatus(Integer status) {
        return tenantMapper.selectListByStatus(status);
    }

    @Override
    public void handleTenantInfo(TenantInfoHandler handler) {
        // 如果禁用，則不執行邏輯
        if (!TenantUtils.isTenantEnable()) {
            return;
        }
        // 獲得租戶
        TenantDO tenant = getTenant(TenantContextHolder.getRequiredTenantId());
        // 執行處理器
        handler.handle(tenant);
    }

    @Override
    public void handleTenantMenu(TenantMenuHandler handler) {
        // 如果禁用，則不執行邏輯
        if (!TenantUtils.isTenantEnable()) {
            return;
        }
        // 獲得租戶，然後獲得選單
        TenantDO tenant = getTenant(TenantContextHolder.getRequiredTenantId());
        Set<Long> menuIds;
        if (isSystemTenant(tenant)) { // 系統租戶，選單是全量的
            menuIds = CollectionUtils.convertSet(menuService.getMenuList(), MenuDO::getId);
        } else {
            menuIds = tenantPackageService.getTenantPackage(tenant.getPackageId()).getMenuIds();
        }
        // 執行處理器
        handler.handle(menuIds);
    }

    /**
     * 是否為內建租戶：使用系統內建套餐的租戶
     */
    private static boolean isSystemTenant(TenantDO tenant) {
        return ObjUtil.equals(tenant.getPackageId(), TenantDO.PACKAGE_ID_SYSTEM);
    }

}
