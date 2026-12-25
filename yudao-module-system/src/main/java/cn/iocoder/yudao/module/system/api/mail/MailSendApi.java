package cn.iocoder.yudao.module.system.api.mail;

import cn.iocoder.yudao.module.system.api.mail.dto.MailSendSingleToUserReqDTO;

import jakarta.validation.Valid;

/**
 * 信箱傳送 API 介面
 *
 * @author 芋道原始碼
 */
public interface MailSendApi {

    /**
     * 傳送單條信箱給 Admin 使用者
     *
     * 在 mail 為空時，使用 userId 載入對應 Admin 的信箱
     *
     * @param reqDTO 傳送請求
     * @return 傳送日誌編號
     */
    Long sendSingleMailToAdmin(@Valid MailSendSingleToUserReqDTO reqDTO);

    /**
     * 傳送單條信箱給 Member 使用者
     *
     * 在 mail 為空時，使用 userId 載入對應 Member 的信箱
     *
     * @param reqDTO 傳送請求
     * @return 傳送日誌編號
     */
    Long sendSingleMailToMember(@Valid MailSendSingleToUserReqDTO reqDTO);

}
