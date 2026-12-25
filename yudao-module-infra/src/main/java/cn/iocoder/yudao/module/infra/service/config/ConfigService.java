package cn.iocoder.yudao.module.infra.service.config;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.infra.controller.admin.config.vo.ConfigPageReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.config.vo.ConfigSaveReqVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.config.ConfigDO;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 參數設定 Service 介面
 *
 * @author 芋道原始碼
 */
public interface ConfigService {

    /**
     * 建立參數設定
     *
     * @param createReqVO 建立資訊
     * @return 配置編號
     */
    Long createConfig(@Valid ConfigSaveReqVO createReqVO);

    /**
     * 更新參數設定
     *
     * @param updateReqVO 更新資訊
     */
    void updateConfig(@Valid ConfigSaveReqVO updateReqVO);

    /**
     * 刪除參數設定
     *
     * @param id 配置編號
     */
    void deleteConfig(Long id);

    /**
     * 批次刪除參數設定
     *
     * @param ids 配置編號列表
     */
    void deleteConfigList(List<Long> ids);

    /**
     * 獲得參數設定
     *
     * @param id 配置編號
     * @return 參數設定
     */
    ConfigDO getConfig(Long id);

    /**
     * 根據參數鍵，獲得參數設定
     *
     * @param key 配置鍵
     * @return 參數設定
     */
    ConfigDO getConfigByKey(String key);

    /**
     * 獲得參數設定分頁列表
     *
     * @param reqVO 分頁條件
     * @return 分頁列表
     */
    PageResult<ConfigDO> getConfigPage(ConfigPageReqVO reqVO);

}
