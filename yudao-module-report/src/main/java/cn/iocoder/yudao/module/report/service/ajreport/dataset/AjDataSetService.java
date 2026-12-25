package cn.iocoder.yudao.module.report.service.ajreport.dataset;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.AjDataSetCodeRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.AjDataSetCopyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.AjDataSetImportRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.AjDataSetPageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.AjDataSetParamVerifyReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.AjDataSetRespVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.AjDataSetSaveReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.AjDataSetTestReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.dataset.vo.AjDataSetTestRespVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.dataset.AjDataSetDO;
import cn.iocoder.yudao.module.report.service.ajreport.dataset.bo.AjDataSetDefinitionBO;
import com.alibaba.fastjson2.JSONObject;
import jakarta.validation.Valid;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * AJ 資料集 Service 介面
 *
 * @author 芋道原始碼
 */
public interface AjDataSetService {

    // ========== 管理端 ==========

    /**
     * 建立資料集（連同查詢引數、資料轉換）
     *
     * 編碼唯一；結果案例只保留一行；轉換順序號按提交順序從 1 起；含指令碼時要求目前使用者有指令碼許可權
     *
     * @param createReqVO 資料集資訊
     * @return 編號
     */
    Long createDataSet(@Valid AjDataSetSaveReqVO createReqVO);

    /**
     * 更新資料集：帶樂觀鎖，編碼不可修改；查詢引數、資料轉換按編號比對，新增、修改、邏輯刪除
     *
     * 沒有指令碼許可權的使用者修改時，提交的指令碼內容必須和庫裡逐條一致
     *
     * @param updateReqVO 資料集資訊
     */
    void updateDataSet(@Valid AjDataSetSaveReqVO updateReqVO);

    /**
     * 刪除資料集（邏輯刪除）：連帶邏輯刪除查詢引數、資料轉換
     *
     * @param id 編號
     */
    void deleteDataSet(Long id);

    /**
     * 批次刪除資料集
     *
     * @param ids 編號陣列
     */
    void deleteDataSetList(List<Long> ids);

    /**
     * 獲得資料集詳情，連同查詢引數、資料轉換
     *
     * @param id 編號
     * @return 資料集；不存在返回 null
     */
    AjDataSetRespVO getDataSetDetail(Long id);

    /**
     * 獲得資料集分頁
     *
     * @param pageReqVO 分頁條件
     * @return 分頁
     */
    PageResult<AjDataSetDO> getDataSetPage(AjDataSetPageReqVO pageReqVO);

    /**
     * 獲得指定狀態的資料集列表
     *
     * @param status 狀態，參見 CommonStatusEnum 列舉
     * @return 資料集列表
     */
    List<AjDataSetDO> getDataSetListByStatus(Integer status);

    /**
     * 按編碼獲得資料集，最少披露：不含 query、sourceCode、指令碼、sampleResult
     *
     * @param setCode 資料集編碼
     * @return 資料集；不存在返回 null
     */
    AjDataSetCodeRespVO getDataSetByCode(String setCode);

    /**
     * 複製資料集：連同查詢引數、資料轉換，version 按資料庫預設值重設為 0；被複制的資料集含指令碼時要求目前使用者有指令碼許可權
     *
     * @param copyReqVO 被複制的編號、新編碼、新名稱
     * @return 新資料集編號
     */
    Long copyDataSet(@Valid AjDataSetCopyReqVO copyReqVO);

    /**
     * 測試預覽：用請求裡的未儲存內容取數，引數值取示例項；請求裡帶指令碼時要求目前使用者有指令碼許可權。
     * 例外：修改已有資料集（請求帶編號）時，指令碼和庫裡一致即可，沒有指令碼許可權也能測試非指令碼欄位的修改
     *
     * @param testReqVO 請求
     * @return 資料，同 {@link #getDataSetDataPage(String, Map)}；關係型資料來源另帶結果集的列名（查詢 0 行時也有）
     */
    AjDataSetTestRespVO testDataSet(@Valid AjDataSetTestReqVO testReqVO);

    /**
     * 匯出資料集定義：資料集管理的獨立匯出，格式同大屏 ZIP 裡的 dataset.json（見 {@link #exportDataSetDefinitionList(Collection)}）
     *
     * @param ids 資料集編號；目前租戶裡不存在的跳過
     * @return 資料集定義
     */
    List<AjDataSetDefinitionBO> exportDataSetList(Collection<Long> ids);

    /**
     * 匯入資料集定義：資料集管理的獨立匯入，檔案格式同大屏 ZIP 裡的 dataset.json；整批在一個事務裡，任一定義不合法、
     * 引用的資料來源在目前租戶不存在時都不匯入。已存在同編碼的跳過（同 AJ-Report）；含 JS、Groovy 指令碼時要求目前使用者有指令碼許可權
     *
     * @param content 檔案內容
     * @return 新建、跳過的資料集編碼
     */
    AjDataSetImportRespVO importDataSetList(byte[] content);

    /**
     * 驗證資料集引數：執行 JS 驗證規則
     *
     * @param verifyReqVO 完整的引數行（含示例項與驗證規則），作為驗證指令碼的入參
     * @return 布林（是否透過）或字串（替換後的值），同 AJ-Report
     */
    Object verifyDataSetParam(@Valid AjDataSetParamVerifyReqVO verifyReqVO);

    // ========== 供大屏、Excel、分享等模組使用 ==========

    /**
     * 按資料集編碼取數：大屏元件取數、Excel 預覽與匯出、分享訪問的唯一入口
     *
     * 不做許可權判斷（由呼叫方負責）。流程同 AJ-Report：JS 引數驗證 → 引數替換（SQL 資料集為繫結值）→ 按資料來源型別執行 → 資料轉換；
     * 只讀、超時、最大行數等限制預設關閉（同源），由 yudao.report.ajreport.sql 配置開啟
     *
     * @param setCode     資料集編碼
     * @param contextData 查詢引數，可為 null（按空引數處理，同源 getOrDefault(引數名, "")）
     * @return 資料：list 為已經過資料轉換的資料行；total 只有帶分頁引數（pageNo、pageSize）取數時才有值，否則為 0。
     *         資料集編碼為空時返回空資料
     */
    PageResult<JSONObject> getDataSetDataPage(String setCode, Map<String, Object> contextData);

    /**
     * 按資料集編碼分頁取數，total 為資料來源給出的真實總數：大屏表格分頁使用（上游跟進 UP-F23）
     *
     * 不做許可權判斷（由呼叫方負責）。流程同 {@link #getDataSetDataPage(String, Map)}，另要求：
     * 1. 必須帶分頁引數 pageNo、pageSize（前置處理之後仍須同時存在），取值規則同上；缺少時報分頁引數不合法，不按全部資料返回
     * 2. 只支援能給出總數的資料來源：關係型（支援分頁的型別）、MongoDB、Redis。HTTP 資料集、HTTP 資料來源不支援分頁；
     *    Elasticsearch SQL 分頁時 total 恆為 0（同源），不採用。這些型別報不支援分頁，不拉取全部資料再猜總數
     *
     * @param setCode     資料集編碼
     * @param contextData 查詢引數，含 pageNo、pageSize
     * @return 資料：list 為當頁已經過資料轉換的資料行，total 為資料轉換前的總行數。資料集編碼為空時返回空資料
     */
    PageResult<JSONObject> getDataSetDataPageWithTotal(String setCode, Map<String, Object> contextData);

    /**
     * 匯出資料集定義，用於大屏匯出 ZIP 時附帶資料集
     *
     * 每個元素是一個資料集的完整定義（主體、查詢引數、資料轉換），欄位同新表；
     * 不含編號、版本號、審計欄位和資料來源的連線配置；不存在的編碼跳過
     *
     * @param setCodes 資料集編碼
     * @return 資料集定義
     */
    List<AjDataSetDefinitionBO> exportDataSetDefinitionList(Collection<String> setCodes);

    /**
     * 匯入資料集定義，用於大屏匯入 ZIP 時附帶的資料集；已存在同編碼的資料集跳過（同 AJ-Report）
     *
     * 要新建的 SQL 資料集，引用的資料來源必須在目前租戶存在（同頁面新增），否則整批不匯入
     *
     * 呼叫方負責許可權判斷：需要資料集新增許可權；定義裡含 JS、Groovy 指令碼時還需要指令碼許可權，見 {@link #containsDataSetDefinitionScript(List)}
     *
     * @param definitions {@link #exportDataSetDefinitionList(Collection)} 的結果
     */
    void importDataSetDefinitionList(List<AjDataSetDefinitionBO> definitions);

    /**
     * 判斷資料集定義裡是否含指令碼，用於匯入前判斷是否需要指令碼許可權
     *
     * 與 {@link #importDataSetDefinitionList(List)} 用同一套轉換、驗證，呼叫方可在任何寫入之前攔下不合法的定義
     *
     * @param definitions 資料集定義
     * @return 是否含 JS、Groovy 轉換指令碼或 JS 引數驗證規則；定義不合法時丟擲（不當成不含指令碼）
     */
    boolean containsDataSetDefinitionScript(List<AjDataSetDefinitionBO> definitions);

}
