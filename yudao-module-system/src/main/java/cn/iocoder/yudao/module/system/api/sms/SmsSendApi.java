package cn.iocoder.yudao.module.system.api.sms;

import cn.iocoder.yudao.module.system.api.sms.dto.send.SmsSendSingleToUserReqDTO;

import jakarta.validation.Valid;

/**
 * 簡訊傳送 API 介面
 *
 * @author 芋道原始碼
 */
public interface SmsSendApi {

    /**
     * 傳送單條簡訊給 Admin 使用者
     *
     * 在 mobile 為空時，使用 userId 載入對應 Admin 的手機號碼
     *
     * @param reqDTO 傳送請求
     * @return 傳送日誌編號
     */
    Long sendSingleSmsToAdmin(@Valid SmsSendSingleToUserReqDTO reqDTO);

    /**
     * 傳送單條簡訊給 Member 使用者
     *
     * 在 mobile 為空時，使用 userId 載入對應 Member 的手機號碼
     *
     * @param reqDTO 傳送請求
     * @return 傳送日誌編號
     */
    Long sendSingleSmsToMember(@Valid SmsSendSingleToUserReqDTO reqDTO);

}
