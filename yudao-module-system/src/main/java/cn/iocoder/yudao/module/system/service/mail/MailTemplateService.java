package cn.iocoder.yudao.module.system.service.mail;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.mail.vo.template.MailTemplatePageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.mail.vo.template.MailTemplateSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.mail.MailTemplateDO;
import jakarta.validation.Valid;

import java.util.List;
import java.util.Map;

/**
 * 郵件範本 Service 介面
 *
 * @author wangjingyi
 * @since 2022-03-21
 */
public interface MailTemplateService {

    /**
     * 郵件範本建立
     *
     * @param createReqVO 郵件資訊
     * @return 編號
     */
    Long createMailTemplate(@Valid MailTemplateSaveReqVO createReqVO);

    /**
     * 郵件範本修改
     *
     * @param updateReqVO 郵件資訊
     */
    void updateMailTemplate(@Valid MailTemplateSaveReqVO updateReqVO);

    /**
     * 郵件範本刪除
     *
     * @param id 編號
     */
    void deleteMailTemplate(Long id);

    /**
     * 批次刪除郵件範本
     *
     * @param ids 編號列表
     */
    void deleteMailTemplateList(List<Long> ids);

    /**
     * 取得郵件範本
     *
     * @param id 編號
     * @return 郵件範本
     */
    MailTemplateDO getMailTemplate(Long id);

    /**
     * 取得郵件範本分頁
     *
     * @param pageReqVO 範本資訊
     * @return 郵件範本分頁資訊
     */
    PageResult<MailTemplateDO> getMailTemplatePage(MailTemplatePageReqVO pageReqVO);

    /**
     * 取得郵件範本陣列
     *
     * @return 範本陣列
     */
    List<MailTemplateDO> getMailTemplateList();

    /**
     * 取得指定狀態的郵件範本陣列
     *
     * @param status 狀態
     * @return 郵件範本陣列
     */
    List<MailTemplateDO> getMailTemplateListByStatus(Integer status);

    /**
     * 從快取中取得郵件範本
     *
     * @param code 範本編碼
     * @return 郵件範本
     */
    MailTemplateDO getMailTemplateByCodeFromCache(String code);

    /**
     * 郵件範本內容合成
     *
     * @param content 郵件範本
     * @param params 合成引數
     * @return 格式化後的內容
     */
    String formatMailTemplateContent(String content, Map<String, Object> params);

    /**
     * 獲得指定郵件帳號下的郵件範本數量
     *
     * @param accountId 帳號編號
     * @return 數量
     */
    long getMailTemplateCountByAccountId(Long accountId);

}
