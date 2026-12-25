package cn.iocoder.yudao.module.report.service.ajreport.share;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.HexUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.framework.security.core.service.SecurityFrameworkService;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjShareCreateReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjShareCreateRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjShareDelayReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjSharePageReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report.AjReportDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.share.AjShareDO;
import cn.iocoder.yudao.module.report.dal.mysql.ajreport.share.AjShareMapper;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import cn.iocoder.yudao.module.report.service.ajreport.report.AjReportService;
import com.mzt.logapi.context.LogRecordContext;
import com.mzt.logapi.starter.annotation.LogRecord;
import jakarta.annotation.Resource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Supplier;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.*;
import static cn.iocoder.yudao.module.report.enums.LogRecordConstants.*;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DASHBOARD_SHARE;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_DOCUMENT_SHARE;
import static cn.iocoder.yudao.module.report.enums.PermissionConstants.AJ_PRINT_SHARE;

/**
 * AJ 報表分享 Service 實現類（管理端），移植自 AJ-Report 的 ReportShareServiceImpl
 *
 * 與 AJ 原版的差異：
 * 1. 分享的報表型別取自報表目錄，不信任請求；建立時按功能域驗證大屏、文件（Excel、Word、PDF）或列印範本的分享許可權，並把型別存進分享記錄（report_type），之後不變
 *    為什麼不對齊？源只有一個分享管理許可權，型別只用來拼連結；這裡按型別分別授權，型別取自請求就能繞過驗證
 * 2. 分享碼（password，源 share_password）原樣存口令：隨機 4 位，或建立時自定義的 4 ~ 10 位字母數字（上游跟進 UP-F31）；token_seed 列（源 share_token）存隨機權杖種子，
 *    訪問權杖由 {@link AjShareAccessServiceImpl} 按種子簽發；延期不重新生成種子，同源不讓已發權杖失效
 *    為什麼不對齊？源把分享碼放進 JWT 存庫，這裡庫裡只存口令和種子，不存權杖本身
 * 3. 連結（源 share_url，完整地址）只存應用內路徑 /report/aj/share-link/{分享編碼}，不含域名和前端部署路徑
 *    為什麼不對齊？源存前端傳來的完整地址；這裡由後端按固定路徑生成，展示、複製時由前端按目前站點和路由部署路徑補全，換域名、子路徑後仍可用
 * 4. 有效天數（源 share_valid_type）限制在 0 ~ 3650 天
 *    為什麼不對齊？源不限制；有效天數可在宿主字典裡新增，後端兜底，避免超大天數算出超出資料庫日期範圍的過期時間
 * 5. 延期同源只在原過期時間上順延、不改有效天數；兩處避免出現異常的永久分享：已經永久的分享延期後仍是永久（源順延到 2099 年之後），
 *    延期 0 天（改為永久）時有效天數同步為 0（源保留原天數，列表仍顯示 N 天）
 *    為什麼不對齊？源的永久分享會被順延到 2099 年之後，改為永久後列表仍顯示原天數
 *
 * @author 芋道原始碼
 */
@Service
@Validated
public class AjShareServiceImpl implements AjShareService {

    /**
     * 分享編碼的字符集
     */
    private static final String SHARE_CODE_CHARS = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    /**
     * 分享碼（口令）的字符集
     */
    private static final String PASSWORD_CHARS = "0123456789abcdefghijklmnopqrstuvwxyz";
    /**
     * 分享編碼的長度
     */
    private static final int SHARE_CODE_LENGTH = 8;
    /**
     * 分享碼（口令）的長度
     */
    private static final int PASSWORD_LENGTH = 4;
    /**
     * 分享連結的應用內路徑字首，與前端路由 ReportAjShareLink 一致
     */
    static final String SHARE_LINK_PATH = "/report/aj/share-link/";
    /**
     * 永久有效的過期時間，同源的 DateUtil
     */
    static final LocalDateTime PERMANENT_EXPIRE_TIME = LocalDateTime.of(2099, 1, 1, 0, 0, 0);
    /**
     * 分享編碼撞碼時的最多生成次數
     */
    private static final int SHARE_CODE_MAX_RETRY = 5;
    /**
     * 生成分享編碼、分享碼、權杖種子用的安全隨機數
     */
    private static final SecureRandom RANDOM = new SecureRandom();

    @Resource
    private AjShareMapper shareMapper;

    @Resource
    private AjReportService reportService;
    @Resource
    private SecurityFrameworkService securityFrameworkService;

    /**
     * 分享編碼生成器；單元測試替換它來模擬撞碼
     */
    private Supplier<String> shareCodeGenerator = () -> randomString(SHARE_CODE_CHARS, SHARE_CODE_LENGTH);

    void setShareCodeGenerator(Supplier<String> shareCodeGenerator) {
        this.shareCodeGenerator = shareCodeGenerator;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @LogRecord(type = AJ_SHARE_TYPE, subType = AJ_SHARE_CREATE_SUB_TYPE, bizNo = "{{#share.id}}",
            success = AJ_SHARE_CREATE_SUCCESS)
    public AjShareCreateRespVO createShare(AjShareCreateReqVO createReqVO) {
        // 1.1 按編碼讀目前報表
        AjReportDO report = reportService.getReportByCode(createReqVO.getReportCode());
        if (report == null) {
            throw exception(AJ_REPORT_NOT_EXISTS);
        }
        // 1.2 驗證目前使用者有該型別的分享許可權、在報表的可見範圍內
        validateSharePermission(report);
        reportService.validateReportReadable(report);

        // 2.1 生成分享碼（口令：自定義的，或隨機 4 位）、權杖種子、有效期；分享碼與分享編碼（連結）各自獨立，連結仍隨機生成
        String password = createReqVO.isPasswordEnabled()
                ? StrUtil.blankToDefault(createReqVO.getPassword(), randomString(PASSWORD_CHARS, PASSWORD_LENGTH)) : null;
        AjShareDO share = BeanUtils.toBean(createReqVO, AjShareDO.class, o -> o
                .setExpireTime(calcExpireTime(LocalDateTime.now(), createReqVO.getValidDays()))
                .setTokenSeed(newTokenSeed()).setPassword(password)
                .setReportCode(report.getCode()).setReportType(report.getType()).setReportName(report.getName()));
        // 2.2 插入分享：分享編碼衝突時重試
        insertShare(share);

        // 3. 記錄操作日誌上下文；返回的分享碼只在這裡出現一次
        LogRecordContext.putVariable("share", share);
        return new AjShareCreateRespVO(share.getCode(), share.getUrl(), password, share.getExpireTime());
    }

    /**
     * 插入分享：生成分享編碼，衝突時重新生成，最多 {@link #SHARE_CODE_MAX_RETRY} 次
     *
     * @param share 分享，插入後帶上編號、分享編碼、連結
     */
    private void insertShare(AjShareDO share) {
        for (int i = 0; i < SHARE_CODE_MAX_RETRY; i++) {
            String shareCode = shareCodeGenerator.get();
            share.setCode(shareCode).setUrl(SHARE_LINK_PATH + shareCode);
            // 1. 查重包含已刪除的分享：分享編碼不復用，撤銷的連結不會被新分享“復活”
            if (shareMapper.selectCountByCodeIncludeDeleted(shareCode) > 0) {
                continue;
            }
            // 2. 插入；併發撞碼時由 code 唯一索引兜底，重新生成
            try {
                shareMapper.insert(share);
                return;
            } catch (DuplicateKeyException ex) {
                share.setId(null);
            }
        }
        throw exception(AJ_SHARE_CODE_GENERATE_FAILED);
    }

    /**
     * 驗證目前使用者有該報表所屬功能域的分享許可權：大屏要 {@code AJ_DASHBOARD_SHARE}，列印範本要 {@code AJ_PRINT_SHARE}，
     * Excel、Word、PDF 要 {@code AJ_DOCUMENT_SHARE}；各功能域只認自己的分享許可權
     *
     * @param report 報表，型別取自報表目錄
     */
    private void validateSharePermission(AjReportDO report) {
        // 按功能域驗證分享許可權：大屏域、列印域、文件域各認自己的；全部型別都可以分享
        String permission = AjReportTypeEnum.SCREEN_TYPES.contains(report.getType()) ? AJ_DASHBOARD_SHARE
                : AjReportTypeEnum.PRINT_TYPES.contains(report.getType()) ? AJ_PRINT_SHARE : AJ_DOCUMENT_SHARE;
        if (!securityFrameworkService.hasPermission(permission)) {
            throw exception(AJ_SHARE_NO_PERMISSION);
        }
    }

    /**
     * 過期時間：有效天數 ≤ 0 為永久（2099-01-01），否則在 base 上加相應天數，同源的 DateUtil
     */
    static LocalDateTime calcExpireTime(LocalDateTime base, int validDays) {
        if (validDays <= 0) {
            return PERMANENT_EXPIRE_TIME;
        }
        return base.plusDays(validDays);
    }

    /**
     * 權杖種子：32 位元組安全隨機數的十六進位制串
     */
    private static String newTokenSeed() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return HexUtil.encodeHexStr(bytes);
    }

    /**
     * 生成隨機字串：分享編碼、分享碼是訪問憑據，用 SecureRandom（hutool 的 RandomUtil.randomString 用 ThreadLocalRandom，可預測）
     */
    private static String randomString(String chars, int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(chars.charAt(RANDOM.nextInt(chars.length())));
        }
        return sb.toString();
    }

    @Override
    public PageResult<AjShareDO> getSharePage(AjSharePageReqVO pageReqVO) {
        return shareMapper.selectPage(pageReqVO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @LogRecord(type = AJ_SHARE_TYPE, subType = AJ_SHARE_DELAY_SUB_TYPE, bizNo = "{{#delayReqVO.id}}",
            success = AJ_SHARE_DELAY_SUCCESS)
    public void delayShare(AjShareDelayReqVO delayReqVO) {
        // 1.1 驗證分享存在（有效天數由 VO 驗證）：這裡不加鎖，只用來找到報表
        AjShareDO share = delayReqVO.getId() == null ? null : shareMapper.selectById(delayReqVO.getId());
        if (share == null) {
            throw exception(AJ_SHARE_NOT_EXISTS);
        }
        // 1.2 讀目前報表，驗證目前使用者在報表的可見範圍內；報表已刪除時它的分享已一併撤銷，按分享不存在處理
        AjReportDO report = reportService.getReportByCode(share.getReportCode());
        if (report == null) {
            throw exception(AJ_SHARE_NOT_EXISTS);
        }
        reportService.validateReportReadable(report);
        // 1.3 再鎖定分享行並重讀：併發延期按順序在上一次的結果上順延，不會互相覆蓋（不需要前端帶版本號）
        share = shareMapper.selectOneForUpdate(AjShareDO::getId, delayReqVO.getId());
        if (share == null || ObjUtil.notEqual(share.getReportCode(), report.getCode())) {
            throw exception(AJ_SHARE_NOT_EXISTS);
        }

        // 2. 更新過期時間：同源，在原過期時間上順延（已過期的也不從現在重算），只改過期時間，有效天數（建立時選的型別）不變；
        //    已經永久的分享延期後仍是永久；延期 0 天改為永久，有效天數同步為 0
        // 不重新生成權杖種子：延期只是延長有效期，已開啟頁面持有的訪問權杖繼續可用（原版延期也不讓已發權杖失效）
        LocalDateTime base = share.getExpireTime() != null ? share.getExpireTime() : LocalDateTime.now();
        AjShareDO updateObj = new AjShareDO().setId(share.getId());
        if (delayReqVO.getValidDays() <= 0) {
            updateObj.setExpireTime(PERMANENT_EXPIRE_TIME).setValidDays(0);
        } else {
            updateObj.setExpireTime(base.isBefore(PERMANENT_EXPIRE_TIME) ? base.plusDays(delayReqVO.getValidDays()) : base);
        }
        shareMapper.updateById(updateObj);

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("share", share);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @LogRecord(type = AJ_SHARE_TYPE, subType = AJ_SHARE_DELETE_SUB_TYPE, bizNo = "{{#id}}",
            success = AJ_SHARE_DELETE_SUCCESS)
    public void deleteShare(Long id) {
        // 1. 驗證存在
        AjShareDO share = validateShareExists(id);

        // 2. 刪除分享：邏輯刪除即撤銷，匿名訪問每次都重新查庫，已簽發的訪問權杖在下一次請求時失效
        shareMapper.deleteById(id);

        // 3. 記錄操作日誌上下文
        LogRecordContext.putVariable("share", share);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteShareList(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return;
        }
        ids.forEach(id -> getSelf().deleteShare(id));
    }

    @Override
    public void deleteShareListByReportCode(String reportCode) {
        shareMapper.deleteByReportCode(reportCode);
    }

    private AjShareDO validateShareExists(Long id) {
        AjShareDO share = id == null ? null : shareMapper.selectById(id);
        if (share == null) {
            throw exception(AJ_SHARE_NOT_EXISTS);
        }
        return share;
    }

    private AjShareService getSelf() {
        return SpringUtil.getBean(AjShareService.class);
    }

}
