package cn.iocoder.yudao.module.system.api.notify;

import cn.iocoder.yudao.module.system.api.notify.dto.NotifySendSingleToUserReqDTO;

import jakarta.validation.Valid;

/**
 * 站內信傳送 API 介面
 *
 * @author xrcoder
 */
public interface NotifyMessageSendApi {

    /**
     * 傳送單條站內信給 Admin 使用者
     *
     * @param reqDTO 傳送請求
     * @return 傳送訊息 ID
     */
    Long sendSingleMessageToAdmin(@Valid NotifySendSingleToUserReqDTO reqDTO);

    /**
     * 傳送單條站內信給 Member 使用者
     *
     * @param reqDTO 傳送請求
     * @return 傳送訊息 ID
     */
    Long sendSingleMessageToMember(@Valid NotifySendSingleToUserReqDTO reqDTO);

}
