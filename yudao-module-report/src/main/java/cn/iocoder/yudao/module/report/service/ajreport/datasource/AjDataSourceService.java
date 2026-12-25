package cn.iocoder.yudao.module.report.service.ajreport.datasource;

import cn.iocoder.yudao.framework.common.core.KeyValue;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.vo.AjDataSourcePageReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.vo.AjDataSourceSaveReqVO;
import cn.iocoder.yudao.module.report.controller.admin.ajreport.datasource.vo.AjDataSourceTestReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO;
import cn.iocoder.yudao.module.report.enums.ajreport.datasource.AjDataSourceTypeEnum;
import cn.iocoder.yudao.module.report.framework.ajreport.core.datasource.AjDataSourceQuery;
import com.alibaba.fastjson2.JSONObject;
import jakarta.validation.Valid;

import java.util.Collection;
import java.util.List;

/**
 * AJ 資料來源 Service 介面
 *
 * @author 芋道原始碼
 */
public interface AjDataSourceService {

    /**
     * 建立資料來源
     *
     * @param createReqVO 資料來源資訊
     * @return 編號
     */
    Long createDataSource(@Valid AjDataSourceSaveReqVO createReqVO);

    /**
     * 更新資料來源：帶樂觀鎖，編碼、型別不可修改，成功後銷燬舊連線池
     *
     * @param updateReqVO 資料來源資訊
     */
    void updateDataSource(@Valid AjDataSourceSaveReqVO updateReqVO);

    /**
     * 刪除資料來源：邏輯刪除，不做引用檢查（同 AJ-Report），銷燬連線池
     *
     * @param id 編號
     */
    void deleteDataSource(Long id);

    /**
     * 批次刪除資料來源
     *
     * @param ids 編號陣列
     */
    void deleteDataSourceList(List<Long> ids);

    /**
     * 獲得資料來源
     *
     * @param id 編號
     * @return 資料來源
     */
    AjDataSourceDO getDataSource(Long id);

    /**
     * 獲得資料來源分頁
     *
     * @param pageReqVO 分頁條件
     * @return 分頁
     */
    PageResult<AjDataSourceDO> getDataSourcePage(AjDataSourcePageReqVO pageReqVO);

    /**
     * 獲得指定狀態、且型別在指定範圍內的資料來源列表
     *
     * @param status 狀態，參見 CommonStatusEnum 列舉
     * @param types 型別編碼，一般為 {@link #getDataSourceTypeList()} 裡可用的型別；為空時返回空列表
     * @return 資料來源列表
     */
    List<AjDataSourceDO> getDataSourceList(Integer status, Collection<String> types);

    /**
     * 測試連線；失敗丟擲業務異常
     *
     * @param reqVO 型別與連線配置；同源，只按提交的值測試，不讀已儲存的資料來源和口令
     */
    void testConnection(@Valid AjDataSourceTestReqVO reqVO);

    /**
     * 獲得可用的資料來源型別，按字典順序排列
     *
     * 取宿主字典 report_aj_data_source_type 的啟用項，名稱、順序取字典；字典值不是 {@link AjDataSourceTypeEnum} 合法值的忽略。
     * 字典為空或讀取失敗時返回空列表
     *
     * @return 型別列表：key 為型別，value 為顯示名稱
     */
    List<KeyValue<AjDataSourceTypeEnum, String>> getDataSourceTypeList();

    /**
     * 按編碼獲得資料來源，不存在則丟擲業務異常
     *
     * @param code 資料來源編碼
     * @return 資料來源
     */
    AjDataSourceDO getRequiredDataSourceByCode(String code);

    /**
     * 按資料來源取數：按型別交給對應的執行器，連線配置取已儲存的配置
     *
     * 型別須在 {@link AjDataSourceTypeEnum} 裡、且在宿主字典中啟用，否則丟擲業務異常；
     * 連線配置含口令，只交給執行器，不返回前端
     *
     * @param dataSource 資料來源
     * @param query      取數請求
     * @return 資料
     */
    PageResult<JSONObject> query(AjDataSourceDO dataSource, AjDataSourceQuery query);

    /**
     * 驗證資料來源可以取數，同 {@link #query(AjDataSourceDO, AjDataSourceQuery)} 的第 1 步：型別在 {@link AjDataSourceTypeEnum} 裡、
     * 且在宿主字典中啟用，否則丟擲業務異常。用於不經過 query 返回結果的路徑（如資料集結果快取命中），保持字典停用型別的語義；
     * 不驗證資料來源自身的狀態（同 query）
     *
     * @param dataSource 資料來源
     * @return 資料來源型別
     */
    AjDataSourceTypeEnum validateDataSourceQueryable(AjDataSourceDO dataSource);

    /**
     * 按給定的連線配置取數：用於 HTTP 資料集，請求資訊在資料集自身，沒有已儲存的資料來源，同源不驗證字典
     *
     * @param type   資料來源型別
     * @param config 連線配置
     * @param query  取數請求
     * @return 資料
     */
    PageResult<JSONObject> query(AjDataSourceTypeEnum type, JSONObject config, AjDataSourceQuery query);

}
