package cn.iocoder.yudao.module.system.service.sms;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.sms.vo.template.SmsTemplatePageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.sms.vo.template.SmsTemplateSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.sms.SmsTemplateDO;
import jakarta.validation.Valid;

import java.util.List;
import java.util.Map;

/**
 * 簡訊範本 Service 介面
 *
 * @author zzf
 * @since 2021/1/25 9:24
 */
public interface SmsTemplateService {

    /**
     * 建立簡訊範本
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createSmsTemplate(@Valid SmsTemplateSaveReqVO createReqVO);

    /**
     * 更新簡訊範本
     *
     * @param updateReqVO 更新資訊
     */
    void updateSmsTemplate(@Valid SmsTemplateSaveReqVO updateReqVO);

    /**
     * 刪除簡訊範本
     *
     * @param id 編號
     */
    void deleteSmsTemplate(Long id);

    /**
     * 批次刪除簡訊範本
     *
     * @param ids 編號陣列
     */
    void deleteSmsTemplateList(List<Long> ids);

    /**
     * 獲得簡訊範本
     *
     * @param id 編號
     * @return 簡訊範本
     */
    SmsTemplateDO getSmsTemplate(Long id);

    /**
     * 獲得簡訊範本，從快取中
     *
     * @param code 範本編碼
     * @return 簡訊範本
     */
    SmsTemplateDO getSmsTemplateByCodeFromCache(String code);

    /**
     * 獲得簡訊範本分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 簡訊範本分頁
     */
    PageResult<SmsTemplateDO> getSmsTemplatePage(SmsTemplatePageReqVO pageReqVO);

    /**
     * 獲得指定狀態的簡訊範本列表
     *
     * @param status 狀態
     * @return 簡訊範本列表
     */
    List<SmsTemplateDO> getSmsTemplateListByStatus(Integer status);

    /**
     * 獲得指定簡訊渠道下的簡訊範本數量
     *
     * @param channelId 簡訊渠道編號
     * @return 數量
     */
    Long getSmsTemplateCountByChannelId(Long channelId);

    /**
     * 格式化簡訊內容
     *
     * @param content 簡訊範本的內容
     * @param params 內容的引數
     * @return 格式化後的內容
     */
    String formatSmsTemplateContent(String content, Map<String, Object> params);

}
