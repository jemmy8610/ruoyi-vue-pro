package cn.iocoder.yudao.module.system.service.notify;

import java.util.List;
import java.util.Map;

/**
 * 站內信傳送 Service 介面
 *
 * @author xrcoder
 */
public interface NotifySendService {

    /**
     * 傳送單條站內信給管理後台的使用者
     *
     * 在 mobile 為空時，使用 userId 載入對應管理員的手機號碼
     *
     * @param userId 使用者編號
     * @param templateCode 簡訊範本編號
     * @param templateParams 簡訊範本引數
     * @return 傳送日誌編號
     */
    Long sendSingleNotifyToAdmin(Long userId,
                                 String templateCode, Map<String, Object> templateParams);
    /**
     * 傳送單條站內信給使用者 APP 的使用者
     *
     * 在 mobile 為空時，使用 userId 載入對應會員的手機號碼
     *
     * @param userId 使用者編號
     * @param templateCode 站內信範本編號
     * @param templateParams 站內信範本引數
     * @return 傳送日誌編號
     */
    Long sendSingleNotifyToMember(Long userId,
                                  String templateCode, Map<String, Object> templateParams);

    /**
     * 傳送單條站內信給使用者
     *
     * @param userId 使用者編號
     * @param userType 使用者型別
     * @param templateCode 站內信範本編號
     * @param templateParams 站內信範本引數
     * @return 傳送日誌編號
     */
    Long sendSingleNotify( Long userId, Integer userType,
                           String templateCode, Map<String, Object> templateParams);

    default void sendBatchNotify(List<String> mobiles, List<Long> userIds, Integer userType,
                                 String templateCode, Map<String, Object> templateParams) {
        throw new UnsupportedOperationException("暫時不支援該操作，感興趣可以實現該功能喲！");
    }

}
