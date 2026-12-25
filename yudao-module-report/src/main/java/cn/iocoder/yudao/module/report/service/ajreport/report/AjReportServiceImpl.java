package cn.iocoder.yudao.module.report.service.ajreport.report;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportViewScopeEnum;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportCopyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportPageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportSaveReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.report.AjReportMapper;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import cn.iocoder.yudao.module.report.service.ajreport.share.AjShareService;
import cn.iocoder.yudao.module.system.api.permission.PermissionApi;
import cn.iocoder.yudao.module.system.api.permission.RoleApi;
import cn.iocoder.yudao.module.system.api.permission.dto.RoleRespDTO;
import cn.iocoder.yudao.module.system.api.user.AdminUserApi;
import cn.iocoder.yudao.module.system.enums.permission.RoleCodeEnum;
import com.mzt.logapi.context.LogRecordContext;
import com.mzt.logapi.starter.annotation.LogRecord;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.util.*;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertSet;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.enums.LogRecordConstants.*;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DASHBOARD_DESIGN;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DOCUMENT_DESIGN;

/**
 * AJ 報表 Service 實現類，移植自 AJ-Report 的 ReportServiceImpl
 *
 * report_aj_report 單表的讀寫底座：文件域（Excel、Word、PDF）、大屏域、列印域各自的 Controller、Service 都經它讀寫同一張表。
 * 帶 types 引數的方法只操作這些型別的行：型別不在其中的編號、編碼一律按不存在處理（getReport 等返回 null）
 *
 * 與 AJ 原版的差異：
 * 1. 基本資訊與設計內容在同一行（源的大屏、Excel 內容各有子表）：刪除、複製都只動這一行，不需要級聯
 *    為什麼不對齊？一行一張報表，內容不會與目錄脫節；修改基本資訊、儲存設計共用一個版本號
 * 2. 刪除為邏輯刪除（源為物理刪除），並在同一個事務裡撤銷該報表的全部分享（源保留分享）
 *    為什麼不對齊？同宿主約定，BaseDO 統一邏輯刪除；分享保留的話，同編碼重建的新報表會被舊連結開啟
 * 3. 編碼在同租戶未刪除的報表裡唯一，由資料庫唯一索引保證（建在只對未刪除行有值的生成列上；源只在應用層查重）
 * 4. 下載次數在資料庫裡原子加一，不動版本號（源為讀後改，且第一次下載不計數）
 * 5. 芋道新增可見範圍：指定使用者、角色後，只有建立人、管理員和命中的人能訪問這張報表；列表不按它過濾
 *
 * @author 芋道原始碼
 */
@Service
@Validated
public class AjReportServiceImpl implements AjReportService {

    @Resource
    private AjReportMapper reportMapper;

    @Resource
    @Lazy // 延遲載入，避免迴圈依賴
    private AjShareService shareService;

    @Resource
    private SecurityFrameworkService securityFrameworkService;

    @Resource
    private AdminUserApi adminUserApi;
    @Resource
    private RoleApi roleApi;
    @Resource
    private PermissionApi permissionApi;

    @Override
    @LogRecord(type = AJ_REPORT_TYPE, subType = AJ_REPORT_CREATE_SUB_TYPE, bizNo = "{{#report.id}}",
            success = AJ_REPORT_CREATE_SUCCESS)
    public Long createReport(AjReportSaveReqVO createReqVO, Collection<String> types) {
        // 1. 驗證型別屬於本功能域、編碼在同租戶未刪除的報表（含列印範本）中唯一
        if (!types.contains(createReqVO.getType())) {
            throw exception(AJ_REPORT_TYPE_NOT_SUPPORTED, createReqVO.getType());
        }
        validateReportCodeUnique(createReqVO.getCode());

        // 2. 插入報表：剛建立時沒有設計內容；可見範圍預設全部
        AjReportDO report = BeanUtils.toBean(createReqVO, AjReportDO.class,
                obj -> obj.setId(null).setVersion(null).setDownloadCount(0L));
        if (hasViewScope(createReqVO)) {
            fillViewScope(report, createReqVO);
            validateViewScopeIds(report);
        }
        reportMapper.insert(report);

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("report", report);
        return report.getId();
    }

    @Override
    @LogRecord(type = AJ_REPORT_TYPE, subType = AJ_REPORT_UPDATE_SUB_TYPE, bizNo = "{{#updateReqVO.id}}",
            success = AJ_REPORT_UPDATE_SUCCESS)
    public void updateReport(AjReportSaveReqVO updateReqVO, Collection<String> types) {
        // 1.1 驗證存在、在可見範圍內、版本號必填；編碼、型別不可修改
        //     呼叫方已驗證所屬功能域的更新許可權；在可見範圍內的人都可以修改可見範圍
        AjReportDO oldReport = validateReportExists(updateReqVO.getId(), types);
        validateReportReadable(oldReport);
        if (updateReqVO.getVersion() == null) {
            throw exception(AJ_REPORT_VERSION_REQUIRED);
        }
        if (ObjUtil.notEqual(oldReport.getCode(), updateReqVO.getCode())
                || ObjUtil.notEqual(oldReport.getType(), updateReqVO.getType())) {
            throw exception(AJ_REPORT_IMMUTABLE);
        }

        // 1.2 基本資訊：編號、編碼、型別、版本號不寫入（由條件更新的 where 和 version + 1 處理），審計欄位請求裡沒有；
        //     其它欄位為 null 時不更新（前端清空時傳空串）；可見範圍三個欄位都沒傳時都是 null，不更新
        AjReportDO updateObj = BeanUtils.toBean(updateReqVO, AjReportDO.class,
                obj -> obj.setId(null).setCode(null).setType(null).setVersion(null));
        // 1.3 可見範圍：三個欄位都沒傳表示不修改；傳了且與庫裡不同才算修改。有更新許可權、在可見範圍內的人都可以改，名單裡的使用者、角色須屬於目前租戶
        if (hasViewScope(updateReqVO)) {
            fillViewScope(updateObj, updateReqVO);
            if (isViewScopeChanged(oldReport, updateObj)) {
                validateViewScopeIds(updateObj);
            }
        }

        // 2. 更新：版本號不一致時不更新
        if (reportMapper.updateByIdAndVersion(updateObj, oldReport.getId(), types, updateReqVO.getVersion()) == 0) {
            throw buildUpdateFailedException(oldReport.getId(), types);
        }

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("report", oldReport.setName(updateReqVO.getName()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @LogRecord(type = AJ_REPORT_TYPE, subType = AJ_REPORT_DELETE_SUB_TYPE, bizNo = "{{#id}}",
            success = AJ_REPORT_DELETE_SUCCESS)
    public void deleteReport(Long id, Collection<String> types) {
        // 1. 驗證存在、在可見範圍內
        // TODO DONE @AI：不加鎖；改為普通的後設資料查詢。併發刪除同一張報表時，後到的一方在 2.2 影響 0 行，按不存在報錯並回滾
        AjReportDO report = validateReportExists(id, types);
        validateReportReadable(report);

        // 2.1 撤銷該報表的全部分享：與刪除在同一個事務裡，任何一步失敗一起回滾；之後同編碼重建，舊連結、舊權杖都不會恢復
        shareService.deleteShareListByReportCode(report.getCode());
        // 2.2 邏輯刪除報表；之後同編碼可以重新建立
        if (reportMapper.deleteByIdAndTypes(id, types) == 0) {
            throw exception(AJ_REPORT_NOT_EXISTS);
        }

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("report", report);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteReportList(List<Long> ids, Collection<String> types) {
        if (CollUtil.isEmpty(ids)) {
            return;
        }
        ids.forEach(id -> getSelf().deleteReport(id, types));
    }

    @Override
    @LogRecord(type = AJ_REPORT_TYPE, subType = AJ_REPORT_COPY_SUB_TYPE, bizNo = "{{#report.id}}",
            success = AJ_REPORT_COPY_SUCCESS)
    public Long copyReport(AjReportCopyReqVO copyReqVO, Collection<String> types) {
        // 1. 驗證源報表存在、在可見範圍內，新編碼唯一
        AjReportDO source = copyReqVO.getId() == null ? null : reportMapper.selectWithContentById(copyReqVO.getId(), types);
        if (source == null) {
            throw exception(AJ_REPORT_NOT_EXISTS);
        }
        validateReportReadable(source);
        validateReportCodeUnique(copyReqVO.getCode());

        // 2. 複製：逐列取值，不整行照搬。業務列、可見範圍、設計內容取源報表（含下載次數、狀態，與一期一致）；
        //    編號、審計欄位由新增重新生成，版本號取庫列預設值 0；分享不復制
        AjReportDO copy = new AjReportDO().setCode(copyReqVO.getCode()).setName(copyReqVO.getName())
                .setType(source.getType()).setGroupName(source.getGroupName()).setPicUrl(source.getPicUrl())
                .setDescription(source.getDescription()).setAuthor(source.getAuthor()).setStatus(source.getStatus())
                .setDownloadCount(source.getDownloadCount())
                .setViewScope(source.getViewScope()).setViewUserIds(source.getViewUserIds()).setViewRoleIds(source.getViewRoleIds())
                .setContent(source.getContent()).setSetCodes(source.getSetCodes()).setSetParam(source.getSetParam());
        reportMapper.insert(copy);

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("report", copy);
        LogRecordContext.putVariable("sourceReportCode", source.getCode());
        return copy.getId();
    }

    private AjReportDO validateReportExists(Long id, Collection<String> types) {
        AjReportDO report = id == null ? null : reportMapper.selectMetaById(id, types);
        if (report == null) {
            throw exception(AJ_REPORT_NOT_EXISTS);
        }
        return report;
    }

    /**
     * 驗證編碼在同租戶未刪除的報表、列印範本裡唯一；併發建立同編碼時由資料庫唯一索引攔下
     */
    private void validateReportCodeUnique(String reportCode) {
        if (reportMapper.selectMetaByCode(reportCode) != null) {
            throw exception(AJ_REPORT_CODE_DUPLICATE);
        }
    }

    /**
     * 構建條件更新影響 0 行時的異常：報表已不存在（被刪除、型別不符），或版本號不一致
     */
    private ServiceException buildUpdateFailedException(Long id, Collection<String> types) {
        AjReportDO report = reportMapper.selectMetaById(id, types);
        return exception(report == null ? AJ_REPORT_NOT_EXISTS : AJ_DATA_VERSION_CONFLICT);
    }

    @Override
    public AjReportDO getReport(Long id, Collection<String> types) {
        return id == null ? null : reportMapper.selectMetaById(id, types);
    }

    @Override
    public AjReportDO getReportByCode(String reportCode) {
        return StrUtil.isEmpty(reportCode) ? null : reportMapper.selectMetaByCode(reportCode);
    }

    @Override
    public AjReportDO getReportWithContent(Long id, String type) {
        // 按編號取：期間報表被刪除（哪怕同編碼已重建）就取不到，不會讀到另一張報表
        return id == null ? null : reportMapper.selectWithContentById(id, Collections.singletonList(type));
    }

    @Override
    public AjReportDO getReportWithContentByCode(String reportCode, String type) {
        return StrUtil.isEmpty(reportCode) ? null
                : reportMapper.selectWithContentByCode(reportCode, Collections.singletonList(type));
    }

    @Override
    public PageResult<AjReportDO> getReportPage(AjReportPageReqVO pageReqVO, Collection<String> types) {
        return reportMapper.selectPage(pageReqVO, types);
    }

    @Override
    public Integer updateReportContent(Long id, String type, Integer version, AjReportDO updateObj) {
        // 1. 版本號必填：開啟設計器時詳情返回的版本號，從未儲存過內容的報表也有
        if (version == null) {
            throw exception(AJ_REPORT_VERSION_REQUIRED);
        }
        // 2. 更新：版本號一致才儲存並加一，與修改基本資訊共用同一個版本號
        List<String> types = Collections.singletonList(type);
        if (reportMapper.updateByIdAndVersion(updateObj, id, types, version) == 0) {
            throw buildUpdateFailedException(id, types);
        }
        return version + 1;
    }

    @Override
    public void increaseDownloadCount(String reportCode) {
        // 大屏匯出時呼叫：只對大屏計數，報表不存在時忽略，不動版本號
        reportMapper.updateDownloadCountIncr(reportCode, AjReportTypeEnum.SCREEN_TYPES);
    }

    // ========== 可見範圍 ==========

    @Override
    public void validateReportReadable(AjReportDO report) {
        // 只在登入入口呼叫；匿名分享憑權杖訪問，不走這裡
        // 1. 列印範本不啟用可見範圍；範圍是全部時不限制
        if (AjReportTypeEnum.PRINT.getType().equals(report.getType())
                || ObjUtil.notEqual(AjReportViewScopeEnum.ASSIGN.getScope(), report.getViewScope())) {
            return;
        }
        // 2. 建立人、管理員、指定的使用者
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        if (userId != null) {
            if (isCreatorOrAdmin(report, userId) || CollUtil.contains(report.getViewUserIds(), userId)) {
                return;
            }
            // 3. 指定的角色：只認開啟的角色，否則角色被禁用後，靠其它角色仍有選單許可權的人還會命中
            if (CollUtil.isNotEmpty(report.getViewRoleIds())) {
                Set<Long> enabledRoleIds = convertSet(roleApi.getRoleList(report.getViewRoleIds()),
                        RoleRespDTO::getId, role -> CommonStatusEnum.isEnable(role.getStatus()));
                if (CollUtil.isNotEmpty(enabledRoleIds)
                        && CollUtil.contains(permissionApi.getUserRoleIdListByRoleIds(enabledRoleIds), userId)) {
                    return;
                }
            }
        }
        throw exception(AJ_REPORT_NO_ACCESS);
    }

    @Override
    public boolean validateReportViewable(AjReportDO report) {
        // 登入看表、取數前呼叫：沒有設計許可權的人，呼叫方取數只限報表登記過的資料集、資料集宣告過的引數
        boolean design = securityFrameworkService.hasPermission(AjReportTypeEnum.SCREEN_TYPES.contains(report.getType())
                ? AJ_DASHBOARD_DESIGN : AJ_DOCUMENT_DESIGN);
        if (!design && !CommonStatusEnum.isEnable(report.getStatus())) { // 關閉的報表只有能設計的人還能看
            throw exception(AJ_REPORT_NOT_EXISTS);
        }
        validateReportReadable(report);
        return design;
    }

    /**
     * 是否建立人、超級管理員或租戶管理員；creator 存的是登入使用者編號的字串，為空（初始化、搬遷的資料）時不命中
     */
    private boolean isCreatorOrAdmin(AjReportDO report, Long userId) {
        if (String.valueOf(userId).equals(report.getCreator())) {
            return true;
        }
        Set<String> roleCodes = permissionApi.getEnabledUserRoleCodeList(userId);
        return CollUtil.containsAny(CollUtil.emptyIfNull(roleCodes),
                Arrays.asList(RoleCodeEnum.SUPER_ADMIN.getCode(), RoleCodeEnum.TENANT_ADMIN.getCode()));
    }

    private static boolean hasViewScope(AjReportSaveReqVO reqVO) {
        return ObjUtil.isNotNull(reqVO.getViewScope()) || reqVO.getViewUserIds() != null || reqVO.getViewRoleIds() != null;
    }

    /**
     * 把請求裡的可見範圍填入：範圍是指定時名單按請求原樣寫入，範圍是全部時名單清空
     */
    private static void fillViewScope(AjReportDO report, AjReportSaveReqVO reqVO) {
        // 1. 只傳了名單沒傳範圍值：拒絕，不猜是「全部」還是「指定」
        if (reqVO.getViewScope() == null) {
            throw exception(AJ_PARAM_REQUIRED, "可見範圍");
        }
        // 2.1 範圍是全部：名單清空，請求裡帶著的名單不生效
        if (!AjReportViewScopeEnum.ASSIGN.getScope().equals(reqVO.getViewScope())) {
            report.setViewScope(AjReportViewScopeEnum.ALL.getScope())
                    .setViewUserIds(new ArrayList<>()).setViewRoleIds(new ArrayList<>());
            return;
        }
        // 2.2 範圍是指定：名單原樣寫入，沒傳的名單存空
        report.setViewScope(AjReportViewScopeEnum.ASSIGN.getScope())
                .setViewUserIds(ObjUtil.defaultIfNull(reqVO.getViewUserIds(), new ArrayList<>()))
                .setViewRoleIds(ObjUtil.defaultIfNull(reqVO.getViewRoleIds(), new ArrayList<>()));
    }

    /**
     * 可見範圍是否有修改：範圍值相同、兩個名單作為集合分別相同（null 等同空）才算沒改
     */
    private static boolean isViewScopeChanged(AjReportDO oldReport, AjReportDO updateObj) {
        return ObjUtil.notEqual(oldReport.getViewScope(), updateObj.getViewScope())
                || !new HashSet<>(CollUtil.emptyIfNull(oldReport.getViewUserIds())).equals(new HashSet<>(updateObj.getViewUserIds()))
                || !new HashSet<>(CollUtil.emptyIfNull(oldReport.getViewRoleIds())).equals(new HashSet<>(updateObj.getViewRoleIds()));
    }

    /**
     * 驗證名單裡的使用者、角色存在且屬於目前租戶
     */
    private void validateViewScopeIds(AjReportDO report) {
        if (CollUtil.isNotEmpty(report.getViewUserIds())) {
            adminUserApi.validateUserList(report.getViewUserIds());
        }
        if (CollUtil.isNotEmpty(report.getViewRoleIds())) {
            roleApi.validRoleList(report.getViewRoleIds());
        }
    }

    /**
     * 獲得自身的代理物件，解決 AOP 生效問題
     *
     * @return 自己
     */
    private AjReportService getSelf() {
        return SpringUtil.getBean(AjReportService.class);
    }

}
