package cn.iocoder.yudao.module.system.service.sms;

import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.module.system.api.sms.dto.code.SmsCodeValidateReqDTO;
import cn.iocoder.yudao.module.system.api.sms.dto.code.SmsCodeSendReqDTO;
import cn.iocoder.yudao.module.system.api.sms.dto.code.SmsCodeUseReqDTO;

import jakarta.validation.Valid;

/**
 * 簡訊驗證碼 Service 介面
 *
 * @author 芋道原始碼
 */
public interface SmsCodeService {

    /**
     * 建立簡訊驗證碼，並進行傳送
     *
     * @param reqDTO 傳送請求
     */
    void sendSmsCode(@Valid SmsCodeSendReqDTO reqDTO);

    /**
     * 驗證簡訊驗證碼，並進行使用
     * 如果正確，則將驗證碼標記成已使用
     * 如果錯誤，則丟擲 {@link ServiceException} 異常
     *
     * @param reqDTO 使用請求
     */
    void useSmsCode(@Valid SmsCodeUseReqDTO reqDTO);

    /**
     * 檢查驗證碼是否有效
     *
     * @param reqDTO 驗證請求
     */
    void validateSmsCode(@Valid SmsCodeValidateReqDTO reqDTO);

}
