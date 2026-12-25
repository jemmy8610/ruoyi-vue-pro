package cn.iocoder.yudao.module.member.api.config;

import cn.iocoder.yudao.module.member.api.config.dto.MemberConfigRespDTO;

/**
 * 使用者配置 API 介面
 *
 * @author owen
 */
public interface MemberConfigApi {

    /**
     * 獲得會員設定
     *
     * @return 會員設定；還沒有儲存過配置時為空
     */
    MemberConfigRespDTO getConfig();
}
