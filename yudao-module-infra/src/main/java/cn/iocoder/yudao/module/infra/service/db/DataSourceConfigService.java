package cn.iocoder.yudao.module.infra.service.db;

import cn.iocoder.yudao.module.infra.controller.admin.db.vo.DataSourceConfigSaveReqVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.db.DataSourceConfigDO;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 資料來源設定 Service 介面
 *
 * @author 芋道原始碼
 */
public interface DataSourceConfigService {

    /**
     * 建立資料來源設定
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createDataSourceConfig(@Valid DataSourceConfigSaveReqVO createReqVO);

    /**
     * 更新資料來源設定
     *
     * @param updateReqVO 更新資訊
     */
    void updateDataSourceConfig(@Valid DataSourceConfigSaveReqVO updateReqVO);

    /**
     * 刪除資料來源設定
     *
     * @param id 編號
     */
    void deleteDataSourceConfig(Long id);

    /**
     * 批次刪除資料來源設定
     *
     * @param ids 編號列表
     */
    void deleteDataSourceConfigList(List<Long> ids);

    /**
     * 獲得資料來源設定
     *
     * @param id 編號
     * @return 資料來源設定
     */
    DataSourceConfigDO getDataSourceConfig(Long id);

    /**
     * 獲得資料來源設定列表
     *
     * @return 資料來源設定列表
     */
    List<DataSourceConfigDO> getDataSourceConfigList();

}
