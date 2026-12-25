package cn.iocoder.yudao.module.system.service.notify;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.notify.vo.message.NotifyMessageMyPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.notify.vo.message.NotifyMessagePageReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.notify.NotifyMessageDO;
import cn.iocoder.yudao.module.system.dal.dataobject.notify.NotifyTemplateDO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 站內信 Service 介面
 *
 * @author xrcoder
 */
public interface NotifyMessageService {

    /**
     * 建立站內信
     *
     * @param userId 使用者編號
     * @param userType 使用者型別
     * @param template 範本資訊
     * @param templateContent 範本內容
     * @param templateParams 範本引數
     * @return 站內信編號
     */
    Long createNotifyMessage(Long userId, Integer userType,
                             NotifyTemplateDO template, String templateContent, Map<String, Object> templateParams);

    /**
     * 獲得站內信分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 站內信分頁
     */
    PageResult<NotifyMessageDO> getNotifyMessagePage(NotifyMessagePageReqVO pageReqVO);

    /**
     * 獲得【我的】站內信分頁
     *
     * @param pageReqVO 分頁查詢
     * @param userId 使用者編號
     * @param userType 使用者型別
     * @return 站內信分頁
     */
    PageResult<NotifyMessageDO> getMyNotifyMessagePage(NotifyMessageMyPageReqVO pageReqVO, Long userId, Integer userType);

    /**
     * 獲得站內信
     *
     * @param id 編號
     * @return 站內信
     */
    NotifyMessageDO getNotifyMessage(Long id);

    /**
     * 獲得【我的】未讀站內信列表
     *
     * @param userId   使用者編號
     * @param userType 使用者型別
     * @param size     數量
     * @return 站內信列表
     */
    List<NotifyMessageDO> getUnreadNotifyMessageList(Long userId, Integer userType, Integer size);

    /**
     * 統計使用者未讀站內信條數
     *
     * @param userId   使用者編號
     * @param userType 使用者型別
     * @return 返回未讀站內信條數
     */
    Long getUnreadNotifyMessageCount(Long userId, Integer userType);

    /**
     * 標記站內信為已讀
     *
     * @param ids    站內信編號集合
     * @param userId 使用者編號
     * @param userType 使用者型別
     * @return 更新到的條數
     */
    int updateNotifyMessageListRead(Collection<Long> ids, Long userId, Integer userType);

    /**
     * 標記所有站內信為已讀
     *
     * @param userId   使用者編號
     * @param userType 使用者型別
     * @return 更新到的條數
     */
    int updateAllNotifyMessageRead(Long userId, Integer userType);

}
