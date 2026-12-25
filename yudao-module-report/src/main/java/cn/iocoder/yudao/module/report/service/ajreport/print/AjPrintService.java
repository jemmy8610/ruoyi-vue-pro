package cn.iocoder.yudao.module.report.service.ajreport.print;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.AjDataSetCodeRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintCopyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintDataReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintDesignReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintSaveReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.print.vo.AjPrintRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportPageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.report.vo.AjReportRespVO;
import com.alibaba.fastjson2.JSONObject;
import jakarta.validation.Valid;

import java.util.List;

/**
 * AJ 列印範本（HiPrint）Service 介面
 *
 * @author 芋道原始碼
 */
public interface AjPrintService {

    /**
     * 建立列印範本
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createPrint(@Valid AjPrintSaveReqVO createReqVO);

    /**
     * 更新列印範本的基本資訊：名稱、備註。編碼建立後不可改；版式、關聯的資料集不在這裡改，見 {@link #designPrint}
     *
     * 必須帶版本號，與儲存設計共用一個版本號，樂觀鎖衝突時報版本衝突
     *
     * @param updateReqVO 更新資訊
     */
    void updatePrint(@Valid AjPrintSaveReqVO updateReqVO);

    /**
     * 儲存列印範本的設計：版式內容、關聯的資料集
     *
     * 設計內容與基本資訊共用版本號
     *
     * @param reqVO 設計內容
     * @return 儲存後的版本號，設計器下次儲存時帶回
     */
    Integer designPrint(@Valid AjPrintDesignReqVO reqVO);

    /**
     * 刪除列印範本
     *
     * @param id 編號
     */
    void deletePrint(Long id);

    /**
     * 複製列印範本：內容同源，使用新編碼、新名稱
     *
     * @param copyReqVO 複製資訊
     * @return 新範本編號
     */
    Long copyPrint(@Valid AjPrintCopyReqVO copyReqVO);

    /**
     * 獲得列印範本
     *
     * @param id 編號
     * @return 列印範本；不存在返回 null
     */
    AjPrintRespVO getPrint(Long id);

    /**
     * 按編碼獲得列印範本（業務頁列印用），只取開啟的；不存在時報“列印範本不存在”
     *
     * @param code 範本編碼
     * @return 列印範本
     */
    AjPrintRespVO getPrintByCode(String code);

    /**
     * 獲得列印範本分頁：與大屏、文件共用報表列表的查詢條件、返回欄位（含關聯的資料集編碼）、排序
     *
     * @param pageReqVO 分頁查詢
     * @return 列印範本分頁
     */
    PageResult<AjReportRespVO> getPrintPage(AjReportPageReqVO pageReqVO);

    /**
     * 獲得範本關聯的資料集（最少披露：欄位、查詢引數），後台預覽填查詢引數用
     *
     * @param id 範本編號
     * @return 資料集；範本未關聯、關聯的資料集已刪除時返回 null
     */
    AjDataSetCodeRespVO getPrintDataSet(Long id);

    /**
     * 按庫裡儲存的範本關聯的資料集取數：後台預覽、列印用。資料集編碼只取自服務端讀取的範本，請求裡的查詢引數
     * 只取該資料集、且資料集宣告過的引數；不做許可權判斷（由呼叫方負責）
     *
     * @param reqVO 範本編號、開啟時的範本版本號、查詢引數
     * @return 資料行，已經過資料轉換；沒有資料時為空列表
     */
    List<JSONObject> getPrintData(@Valid AjPrintDataReqVO reqVO);

    /**
     * 匿名分享讀取列印範本：只讀預覽用，不做許可權判斷，由呼叫方驗證分享權杖
     *
     * @param id 範本編號，取自驗證分享權杖時確認的那一行
     * @return 列印範本；已不存在時返回 null
     */
    AjPrintRespVO getPrintForShare(Long id);

    /**
     * 匿名分享按範本關聯的資料集取數：資料集只取庫裡儲存的關聯，查詢引數只取該資料集宣告過的，按匿名取數（沒有登入使用者變數）
     *
     * @param id       範本編號，取自驗證分享權杖時確認的那一行
     * @param setParam 查詢引數，可為空
     * @return 資料行；範本沒有關聯資料集時為空列表
     */
    List<JSONObject> getPrintDataForShare(Long id, String setParam);

}
