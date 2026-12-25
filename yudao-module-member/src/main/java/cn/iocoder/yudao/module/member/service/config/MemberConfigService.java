package cn.iocoder.yudao.module.member.service.config;

import cn.iocoder.yudao.module.member.controller.admin.config.vo.MemberConfigSaveReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.config.MemberConfigDO;

import jakarta.validation.Valid;

/**
 * 會員設定 Service 介面
 *
 * @author QingX
 */
public interface MemberConfigService {

    /**
     * 儲存會員設定
     *
     * @param saveReqVO 更新資訊
     */
    void saveConfig(@Valid MemberConfigSaveReqVO saveReqVO);

    /**
     * 獲得會員設定
     *
     * @return 會員設定
     */
    MemberConfigDO getConfig();

}
