package cn.iocoder.yudao.module.system.service.sms;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.sms.vo.channel.SmsChannelPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.sms.vo.channel.SmsChannelSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.sms.SmsChannelDO;
import cn.iocoder.yudao.module.system.framework.sms.core.client.SmsClient;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 簡訊渠道 Service 介面
 *
 * @author zzf
 * @since 2021/1/25 9:24
 */
public interface SmsChannelService {

    /**
     * 建立簡訊渠道
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createSmsChannel(@Valid SmsChannelSaveReqVO createReqVO);

    /**
     * 更新簡訊渠道
     *
     * @param updateReqVO 更新資訊
     */
    void updateSmsChannel(@Valid SmsChannelSaveReqVO updateReqVO);

    /**
     * 刪除簡訊渠道
     *
     * @param id 編號
     */
    void deleteSmsChannel(Long id);

    /**
     * 批次刪除簡訊渠道
     *
     * @param ids 編號陣列
     */
    void deleteSmsChannelList(List<Long> ids);

    /**
     * 獲得簡訊渠道
     *
     * @param id 編號
     * @return 簡訊渠道
     */
    SmsChannelDO getSmsChannel(Long id);

    /**
     * 獲得所有簡訊渠道列表
     *
     * @return 簡訊渠道列表
     */
    List<SmsChannelDO> getSmsChannelList();

    /**
     * 獲得簡訊渠道分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 簡訊渠道分頁
     */
    PageResult<SmsChannelDO> getSmsChannelPage(SmsChannelPageReqVO pageReqVO);

    /**
     * 獲得簡訊客戶端
     *
     * @param id 編號
     * @return 簡訊客戶端
     */
    SmsClient getSmsClient(Long id);

    /**
     * 獲得簡訊客戶端
     *
     * @param code 編碼
     * @return 簡訊客戶端
     */
    SmsClient getSmsClient(String code);

}
