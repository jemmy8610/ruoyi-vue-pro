package cn.iocoder.yudao.module.system.service.mail;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.mail.vo.template.MailTemplatePageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.mail.vo.template.MailTemplateSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.mail.MailTemplateDO;
import jakarta.validation.Valid;

import java.util.List;
import java.util.Map;

/**
 * 郵件模版 Service 介面
 *
 * @author wangjingyi
 * @since 2022-03-21
 */
public interface MailTemplateService {

    /**
     * 郵件模版建立
     *
     * @param createReqVO 郵件資訊
     * @return 編號
     */
    Long createMailTemplate(@Valid MailTemplateSaveReqVO createReqVO);

    /**
     * 郵件模版修改
     *
     * @param updateReqVO 郵件資訊
     */
    void updateMailTemplate(@Valid MailTemplateSaveReqVO updateReqVO);

    /**
     * 郵件模版刪除
     *
     * @param id 編號
     */
    void deleteMailTemplate(Long id);

    /**
     * 批次刪除郵件模版
     *
     * @param ids 編號列表
     */
    void deleteMailTemplateList(List<Long> ids);

    /**
     * 獲取郵件模版
     *
     * @param id 編號
     * @return 郵件模版
     */
    MailTemplateDO getMailTemplate(Long id);

    /**
     * 獲取郵件模版分頁
     *
     * @param pageReqVO 模版資訊
     * @return 郵件模版分頁資訊
     */
    PageResult<MailTemplateDO> getMailTemplatePage(MailTemplatePageReqVO pageReqVO);

    /**
     * 獲取郵件模板陣列
     *
     * @return 模版陣列
     */
    List<MailTemplateDO> getMailTemplateList();

    /**
     * 獲取指定狀態的郵件模版陣列
     *
     * @param status 狀態
     * @return 郵件模版陣列
     */
    List<MailTemplateDO> getMailTemplateListByStatus(Integer status);

    /**
     * 從快取中獲取郵件模版
     *
     * @param code 模板編碼
     * @return 郵件模板
     */
    MailTemplateDO getMailTemplateByCodeFromCache(String code);

    /**
     * 郵件模版內容合成
     *
     * @param content 郵件模版
     * @param params 合成引數
     * @return 格式化後的內容
     */
    String formatMailTemplateContent(String content, Map<String, Object> params);

    /**
     * 獲得指定郵件帳號下的郵件模板數量
     *
     * @param accountId 帳號編號
     * @return 數量
     */
    long getMailTemplateCountByAccountId(Long accountId);

}
