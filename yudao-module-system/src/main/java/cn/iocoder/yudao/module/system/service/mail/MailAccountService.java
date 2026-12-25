package cn.iocoder.yudao.module.system.service.mail;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.system.controller.admin.mail.vo.account.MailAccountPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.mail.vo.account.MailAccountSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.mail.MailAccountDO;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 信箱帳號 Service 介面
 *
 * @author wangjingyi
 * @since 2022-03-21
 */
public interface MailAccountService {

    /**
     * 建立信箱帳號
     *
     * @param createReqVO 信箱帳號資訊
     * @return 編號
     */
    Long createMailAccount(@Valid MailAccountSaveReqVO createReqVO);

    /**
     * 修改信箱帳號
     *
     * @param updateReqVO 信箱帳號資訊
     */
    void updateMailAccount(@Valid MailAccountSaveReqVO updateReqVO);

    /**
     * 刪除信箱帳號
     *
     * @param id 編號
     */
    void deleteMailAccount(Long id);

    /**
     * 批次刪除信箱帳號
     *
     * @param ids 編號列表
     */
    void deleteMailAccountList(List<Long> ids);

    /**
     * 取得信箱帳號資訊
     *
     * @param id 編號
     * @return 信箱帳號資訊
     */
    MailAccountDO getMailAccount(Long id);

    /**
     * 從快取中取得信箱帳號
     *
     * @param id 編號
     * @return 信箱帳號
     */
    MailAccountDO getMailAccountFromCache(Long id);

    /**
     * 取得信箱帳號分頁資訊
     *
     * @param pageReqVO 信箱帳號分頁引數
     * @return 信箱帳號分頁資訊
     */
    PageResult<MailAccountDO> getMailAccountPage(MailAccountPageReqVO pageReqVO);

    /**
     * 取得信箱陣列資訊
     *
     * @return 信箱帳號資訊陣列
     */
    List<MailAccountDO> getMailAccountList();

}
