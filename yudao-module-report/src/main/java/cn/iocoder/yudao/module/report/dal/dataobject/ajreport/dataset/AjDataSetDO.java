package cn.iocoder.yudao.module.report.dal.dataobject.ajreport.dataset;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.datasource.AjDataSourceDO;
import cn.iocoder.yudao.module.report.enums.ajreport.dataset.AjDataSetTypeEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.*;

/**
 * AJ 資料集 DO
 *
 * @author 芋道原始碼
 */
@TableName("report_aj_data_set")
@KeySequence("report_aj_data_set_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AjDataSetDO extends BaseDO {

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 資料集編碼，唯一，建立後不可修改
     */
    private String code;
    /**
     * 資料集名稱
     */
    private String name;
    /**
     * 資料集描述
     */
    private String description;
    /**
     * 資料集型別
     *
     * 列舉 {@link AjDataSetTypeEnum}；決定 {@link #query} 的格式和取數方式
     */
    private String type;
    /**
     * 資料來源編碼，http 型別為空
     *
     * 關聯 {@link AjDataSourceDO#getCode()}
     */
    private String sourceCode;
    /**
     * 查詢內容
     *
     * sql 型別為查詢 SQL，可含 ${引數名}；
     * http 型別為請求資訊 JSON（apiUrl、method、header、body）
     */
    private String query;
    /**
     * 結果樣例 JSON，只保留第一行，用於設計器列出可選欄位
     */
    private String sampleResult;
    /**
     * 狀態
     *
     * 列舉 {@link CommonStatusEnum}；關閉的資料集不出現在精簡列表裡
     */
    private Integer status;
    /**
     * 結果快取時長，單位：秒；0 表示不快取（預設）
     *
     * 對應 AJ-Report Pro 的 cache_time（Pro 只有欄位、取數鏈沒有使用）。生效範圍見 AjDataSetResultCache
     */
    private Integer cacheTime;
    /**
     * 版本號，樂觀鎖
     */
    @Version
    private Integer version;

}
