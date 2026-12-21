package cn.iocoder.yudao.module.system.service.notify;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.notify.vo.template.NotifyTemplatePageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.notify.vo.template.NotifyTemplateSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.notify.NotifyTemplateDO;
import jakarta.validation.Valid;

import java.util.List;
import java.util.Map;

/**
 * 站內信模版 Service 介面
 *
 * @author xrcoder
 */
public interface NotifyTemplateService {

    /**
     * 建立站內信模版
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createNotifyTemplate(@Valid NotifyTemplateSaveReqVO createReqVO);

    /**
     * 更新站內信模版
     *
     * @param updateReqVO 更新資訊
     */
    void updateNotifyTemplate(@Valid NotifyTemplateSaveReqVO updateReqVO);

    /**
     * 刪除站內信模版
     *
     * @param id 編號
     */
    void deleteNotifyTemplate(Long id);

    /**
     * 批次刪除站內信模版
     *
     * @param ids 編號列表
     */
    void deleteNotifyTemplateList(List<Long> ids);

    /**
     * 獲得站內信模版
     *
     * @param id 編號
     * @return 站內信模版
     */
    NotifyTemplateDO getNotifyTemplate(Long id);

    /**
     * 獲得站內信模板，從快取中
     *
     * @param code 模板編碼
     * @return 站內信模板
     */
    NotifyTemplateDO getNotifyTemplateByCodeFromCache(String code);

    /**
     * 獲得站內信模版分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 站內信模版分頁
     */
    PageResult<NotifyTemplateDO> getNotifyTemplatePage(NotifyTemplatePageReqVO pageReqVO);

    /**
     * 獲得指定狀態的站內信模版列表
     *
     * @param status 狀態
     * @return 站內信模版列表
     */
    List<NotifyTemplateDO> getNotifyTemplateListByStatus(Integer status);

    /**
     * 格式化站內信內容
     *
     * @param content 站內信模板的內容
     * @param params 站內信內容的引數
     * @return 格式化後的內容
     */
    String formatNotifyTemplateContent(String content, Map<String, Object> params);

}
