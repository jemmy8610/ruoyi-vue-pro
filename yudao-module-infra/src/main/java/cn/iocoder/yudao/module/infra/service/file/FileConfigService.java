package cn.iocoder.yudao.module.infra.service.file;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.config.FileConfigPageReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.file.vo.config.FileConfigSaveReqVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.file.FileConfigDO;
import cn.iocoder.yudao.module.infra.framework.file.core.client.FileClient;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 檔案設定 Service 介面
 *
 * @author 芋道原始碼
 */
public interface FileConfigService {

    /**
     * 建立檔案設定
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createFileConfig(@Valid FileConfigSaveReqVO createReqVO);

    /**
     * 更新檔案設定
     *
     * @param updateReqVO 更新資訊
     */
    void updateFileConfig(@Valid FileConfigSaveReqVO updateReqVO);

    /**
     * 更新檔案設定為 Master
     *
     * @param id 編號
     */
    void updateFileConfigMaster(Long id);

    /**
     * 刪除檔案設定
     *
     * @param id 編號
     */
    void deleteFileConfig(Long id);

    /**
     * 批次刪除檔案設定
     *
     * @param ids 編號列表
     */
    void deleteFileConfigList(List<Long> ids);

    /**
     * 獲得檔案設定
     *
     * @param id 編號
     * @return 檔案設定
     */
    FileConfigDO getFileConfig(Long id);

    /**
     * 獲得檔案設定分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 檔案設定分頁
     */
    PageResult<FileConfigDO> getFileConfigPage(FileConfigPageReqVO pageReqVO);

    /**
     * 測試檔案設定是否正確，透過上傳檔案
     *
     * @param id 編號
     * @return 檔案 URL
     */
    String testFileConfig(Long id) throws Exception;

    /**
     * 獲得指定編號的檔案客戶端
     *
     * @param id 配置編號
     * @return 檔案客戶端
     */
    FileClient getFileClient(Long id);

    /**
     * 獲得 Master 檔案客戶端
     *
     * @return 檔案客戶端
     */
    FileClient getMasterFileClient();

}
