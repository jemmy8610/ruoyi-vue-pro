package cn.iocoder.yudao.module.system.service.auth;

import cn.hutool.core.lang.Pair;
import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import cn.iocoder.yudao.module.system.controller.admin.auth.vo.AuthQrcodeCreateRespVO;
import cn.iocoder.yudao.module.system.controller.admin.auth.vo.AuthQrcodePollReqVO;
import cn.iocoder.yudao.module.system.dal.redis.auth.AdminAuthQrcodeRedisDAO;
import cn.iocoder.yudao.module.system.enums.auth.AuthQrcodeStatusEnum;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

/**
 * 管理後台掃碼登入QR Code Service 實現類
 *
 * @author 芋道原始碼
 */
@Service
public class AdminAuthQrcodeServiceImpl implements AdminAuthQrcodeService {

    /**
     * 手機端識別登入QR Code的字首，不包含電腦領取憑證
     */
    private static final String QRCODE_PREFIX = "YuDaoLogin:";

    @Resource
    private AdminAuthQrcodeRedisDAO qrcodeRedisDAO;

    @Override
    public AuthQrcodeCreateRespVO createAuthQrcode() {
        String qrcodeId = IdUtil.simpleUUID();
        String secret = IdUtil.simpleUUID();
        qrcodeRedisDAO.create(qrcodeId, DigestUtil.sha256Hex(secret));
        return new AuthQrcodeCreateRespVO().setQrcodeId(qrcodeId).setSecret(secret)
                .setQrContent(QRCODE_PREFIX + qrcodeId).setExpiresIn((int) AdminAuthQrcodeRedisDAO.EXPIRE_TIME.getSeconds());
    }

    @Override
    public void confirmAuthQrcode(String qrcodeId, Long userId) {
        qrcodeRedisDAO.confirm(qrcodeId, userId);
    }

    @Override
    public Pair<AuthQrcodeStatusEnum, Long> pollAuthQrcode(AuthQrcodePollReqVO reqVO) {
        return qrcodeRedisDAO.poll(reqVO.getQrcodeId(), DigestUtil.sha256Hex(reqVO.getSecret()));
    }

}
