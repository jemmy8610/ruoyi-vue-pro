package cn.iocoder.yudao.module.report.service.ureport2;

import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.tenant.core.context.TenantContextHolder;
import cn.iocoder.yudao.framework.tenant.core.util.TenantUtils;
import cn.iocoder.yudao.module.report.controller.admin.ureport2.vo.UReport2FilePageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ureport2.vo.UReport2FileSaveReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ureport2.UReport2FileDO;
import cn.iocoder.yudao.module.report.dal.mysql.ureport2.UReport2FileMapper;
import cn.iocoder.yudao.module.report.dal.redis.ureport2.UReport2FileVersionRedisDAO;
import cn.iocoder.yudao.module.report.framework.ureport2.core.cache.UReport2ReportDefinitionCache;
import cn.iocoder.yudao.module.report.framework.ureport2.core.util.UReport2FileNameUtils;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.UREPORT2_FILE_NOT_EXISTS;

/**
 * UReport2 報表範本 Service 實現類
 *
 * 範本名稱都先透過 {@link UReport2FileNameUtils#normalize(String)} 規範化，保證與資料庫的比較規則一致
 *
 * 儲存、刪除時，先寫入資料庫（沒有外層事務，自動提交），再透過 {@link UReport2FileVersionRedisDAO} 釋出新的版本號，各例項的範本快取據此失效。
 * 刪除時，還會移除本例項的範本快取：設計器、管理後台的刪除，都經過 {@link #deleteFile(UReport2FileDO)}
 * 同名範本的併發儲存、刪除不做額外處理。
 * 注意：資料庫與 Redis 不是同一個事務。如果資料庫已提交、釋出版本號失敗（例如說 Redis 此時不可用），會丟擲異常，
 * 各例項可能繼續使用舊的範本快取，直到該範本下一次儲存、刪除成功，或者重啟例項
 *
 * @author 芋道原始碼
 */
@Service
@Validated
public class UReport2FileServiceImpl implements UReport2FileService {

    @Resource
    private UReport2FileMapper ureport2FileMapper;

    @Resource
    private UReport2FileVersionRedisDAO ureport2FileVersionRedisDAO;

    /**
     * 範本快取；關閉 UReport2 時為 null
     */
    @Autowired(required = false) // 由於 ureport.enabled 設定項，可以關閉 UReport2Configuration 的功能，所以這裡只能不強制注入
    private UReport2ReportDefinitionCache reportDefinitionCache;

    @Override
    public String saveFile(UReport2FileSaveReqVO saveReqVO) {
        Long tenantId = getTenantId();
        String name = UReport2FileNameUtils.normalize(saveReqVO.getName());
        UReport2FileDO file = ureport2FileMapper.selectByName(name);
        if (file == null) {
            // 情況一：不存在，則建立
            ureport2FileMapper.insert(new UReport2FileDO().setName(name).setContent(saveReqVO.getContent()));
        } else {
            // 情況二：已存在，則更新內容
            ureport2FileMapper.updateById(new UReport2FileDO().setId(file.getId()).setContent(saveReqVO.getContent()));
        }
        // 資料庫已提交，釋出新的版本號
        return publishVersion(tenantId, name);
    }

    @Override
    public void deleteFileByName(String fileName) {
        UReport2FileDO file = ureport2FileMapper.selectByName(UReport2FileNameUtils.normalize(fileName));
        if (file == null) {
            throw exception(UREPORT2_FILE_NOT_EXISTS);
        }
        deleteFile(file);
    }

    @Override
    public void deleteFile(Long id) {
        UReport2FileDO file = ureport2FileMapper.selectById(id);
        if (file == null) {
            throw exception(UREPORT2_FILE_NOT_EXISTS);
        }
        deleteFile(file);
    }

    private void deleteFile(UReport2FileDO file) {
        // 邏輯刪除，刪除後可以重新建立同名範本
        ureport2FileMapper.deleteById(file.getId());
        // 舊資料的名稱可能帶有尾部空格，所以先規範化
        String name = UReport2FileNameUtils.normalize(file.getName());
        try {
            // 資料庫已提交，釋出新的版本號，避免各例項繼續預覽已刪除的範本
            publishVersion(getTenantId(), name);
        } finally {
            // 移除本例項的範本快取（沒有過期時間），即使釋出版本號失敗，也不再保留已刪除範本的快取
            if (reportDefinitionCache != null) {
                reportDefinitionCache.onFileDeleted(UReport2FileNameUtils.addPrefix(name));
            }
        }
    }

    @Override
    public UReport2FileDO getFileByName(String name) {
        return ureport2FileMapper.selectByName(UReport2FileNameUtils.normalize(name));
    }

    @Override
    public List<UReport2FileDO> getFileList() {
        return ureport2FileMapper.selectListWithoutContent();
    }

    @Override
    public PageResult<UReport2FileDO> getFilePage(UReport2FilePageReqVO pageReqVO) {
        return ureport2FileMapper.selectPage(pageReqVO);
    }

    /**
     * 釋出範本的新版本號
     *
     * @param tenantId 租戶編號
     * @param name 範本名稱，不包含儲存字首
     * @return 新的版本號
     */
    private String publishVersion(Long tenantId, String name) {
        // 版本號與 UReport2 的範本快取共用，按包含儲存字首的範本名稱儲存
        return ureport2FileVersionRedisDAO.refresh(tenantId, UReport2FileNameUtils.addPrefix(name));
    }

    private static Long getTenantId() {
        return ObjUtil.defaultIfNull(TenantContextHolder.getTenantId(), TenantUtils.GLOBAL_TENANT_ID);
    }

}
