package cn.iocoder.yudao.module.report.dal.dataobject.ajreport.report;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.mybatis.core.type.LongListTypeHandler;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportViewScopeEnum;
import cn.iocoder.yudao.module.report.dal.dataobject.ajreport.dataset.AjDataSetDO;
import cn.iocoder.yudao.module.report.enums.ajreport.report.AjReportTypeEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.Jackson3TypeHandler;
import lombok.*;

import java.util.List;

/**
 * AJ 報表 DO
 *
 * 一行承載一張報表（或一個列印範本）的基本資訊與設計內容，型別見 {@link AjReportTypeEnum}。
 * 版本號由 AjReportMapper 用顯式條件更新，不使用樂觀鎖外掛（它在版本號為 null 時會跳過檢查）。
 * 「同租戶未刪除的編碼唯一」由資料庫的生成列 active_code 加唯一索引保證，該列只給索引用，不進本類
 *
 * @author 芋道原始碼
 */
@TableName(value = "report_aj_report", autoResultMap = true)
@KeySequence("report_aj_report_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AjReportDO extends BaseDO {

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 報表編碼，唯一，建立後不可修改
     */
    private String code;
    /**
     * 報表名稱
     */
    private String name;
    /**
     * 報表分組
     */
    private String groupName;
    /**
     * 報表型別
     *
     * 列舉 {@link AjReportTypeEnum}
     */
    private String type;
    /**
     * 縮圖地址
     */
    private String picUrl;
    /**
     * 報表描述
     */
    private String description;
    /**
     * 報表作者
     */
    private String author;
    /**
     * 下載次數
     */
    private Long downloadCount;
    /**
     * 狀態
     *
     * 列舉 {@link CommonStatusEnum}；關閉後分享連結不可存取
     */
    private Integer status;
    /**
     * 歸屬登記的資料集編碼
     *
     * 每個編碼關聯 {@link AjDataSetDO#getCode()}；庫裡存為 JSON 字串陣列（資料集編碼可以含逗號，逗號分隔會丟資料）。
     * null 和空陣列都表示沒有登記；列印範本至多 1 個
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private List<String> setCodes;
    /**
     * 資料集預設查詢引數 JSON，格式 {資料集編碼: {引數名: 引數值}}；大屏、列印範本為空
     */
    private String setParam;
    /**
     * 設計內容：Excel、Word、PDF 是各自的快照，大屏是 {dashboard, widgets}，列印範本是 {paper, template}；從未儲存過時為 null
     *
     * 列表、後設資料查詢不讀這一列，見 AjReportMapper
     */
    private String content;
    /**
     * 版本號：修改基本資訊、儲存設計內容都驗證它並加一（同一張報表只有這一個版本號）；下載次數加一不動它
     */
    private Integer version;

    /**
     * 可見範圍
     *
     * 列舉 {@link AjReportViewScopeEnum}
     */
    private Integer viewScope;
    /**
     * 指定可見的使用者編號；庫裡存為逗號分隔的字串
     */
    @TableField(typeHandler = LongListTypeHandler.class)
    private List<Long> viewUserIds;
    /**
     * 指定可見的角色編號；庫裡存為逗號分隔的字串
     */
    @TableField(typeHandler = LongListTypeHandler.class)
    private List<Long> viewRoleIds;

}
