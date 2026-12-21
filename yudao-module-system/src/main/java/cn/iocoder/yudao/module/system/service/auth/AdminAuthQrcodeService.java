package cn.iocoder.yudao.module.system.service.auth;

import cn.hutool.core.lang.Pair;
import cn.iocoder.yudao.module.system.controller.admin.auth.vo.AuthQrcodeCreateRespVO;
import cn.iocoder.yudao.module.system.controller.admin.auth.vo.AuthQrcodePollReqVO;
import cn.iocoder.yudao.module.system.enums.auth.AuthQrcodeStatusEnum;

/**
 * 管理後臺掃碼登入二維碼 Service
 *
 * @author 芋道原始碼
 */
public interface AdminAuthQrcodeService {

    /**
     * 生成登入二維碼及僅供電腦領取的憑證
     *
     * @return 二維碼資訊
     */
    AuthQrcodeCreateRespVO createAuthQrcode();

    /**
     * 手機確認登入二維碼
     *
     * @param qrcodeId 二維碼編號
     * @param userId 當前登入的使用者編號
     */
    void confirmAuthQrcode(String qrcodeId, Long userId);

    /**
     * 輪詢並一次性領取登入二維碼對應的使用者
     *
     * @param reqVO 二維碼編號及領取憑證
     * @return 二維碼狀態及確認的使用者編號，等待確認時使用者編號為空
     */
    Pair<AuthQrcodeStatusEnum, Long> pollAuthQrcode(AuthQrcodePollReqVO reqVO);

}
