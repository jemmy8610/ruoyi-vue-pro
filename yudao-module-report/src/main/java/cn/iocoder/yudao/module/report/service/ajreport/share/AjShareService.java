package cn.iocoder.yudao.module.report.service.ajreport.share;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjShareCreateReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjShareCreateRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjShareDelayReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.share.vo.AjSharePageReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.share.AjShareDO;
import jakarta.validation.Valid;

import java.util.List;

/**
 * AJ 報表分享 Service 介面（管理端）
 *
 * @author 芋道原始碼
 */
public interface AjShareService {

    /**
     * 建立分享：按報表型別要求大屏、Excel、Word 或 PDF 的分享許可權
     *
     * @param createReqVO 建立資訊
     * @return 分享編碼、連結、分享碼（僅此一次）、有效期
     */
    AjShareCreateRespVO createShare(@Valid AjShareCreateReqVO createReqVO);

    /**
     * 獲得分享分頁，含已過期的分享；已刪除（撤銷）的不返回
     *
     * @param pageReqVO 分頁查詢
     * @return 分享分頁
     */
    PageResult<AjShareDO> getSharePage(AjSharePageReqVO pageReqVO);

    /**
     * 延期：在原過期時間上順延，不改權杖種子，已簽發的訪問權杖繼續可用
     *
     * @param delayReqVO 延期資訊
     */
    void delayShare(@Valid AjShareDelayReqVO delayReqVO);

    /**
     * 刪除分享（邏輯刪除，即撤銷）；已簽發的訪問權杖在下一次請求時失效
     *
     * @param id 編號
     */
    void deleteShare(Long id);

    /**
     * 批次刪除分享，同一個事務；任一編號不存在時整批迴滾
     *
     * @param ids 編號陣列
     */
    void deleteShareList(List<Long> ids);

    /**
     * 撤銷報表的全部分享（邏輯刪除），刪除報表時在同一個事務裡呼叫；不做許可權判斷
     *
     * @param reportCode 報表編碼
     */
    void deleteShareListByReportCode(String reportCode);

}
