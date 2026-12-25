package cn.iocoder.yudao.module.report.dal.dataobject.ajreport.dataset;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.module.report.enums.ajreport.dataset.AjDataSetTransformStageEnum;
import cn.iocoder.yudao.module.report.enums.ajreport.dataset.AjDataSetTransformTypeEnum;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * AJ 資料集資料轉換 DO
 *
 * 獨立子表：取數時按資料集編碼查詢，按 {@link #sort} 依次執行，指令碼類轉換單獨做許可權判斷；
 * 隨資料集儲存：按編號和庫裡的比對，匹配的修改（含執行順序）、其餘新增、提交裡沒有的邏輯刪除；
 * 沒有狀態、版本號，由資料集的版本號保護
 *
 * @author 芋道原始碼
 */
@TableName("report_aj_data_set_transform")
@KeySequence("report_aj_data_set_transform_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AjDataSetTransformDO extends BaseDO {

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 資料集編碼
     *
     * 關聯 {@link AjDataSetDO#getCode()}
     */
    private String setCode;
    /**
     * 轉換型別
     *
     * 列舉 {@link AjDataSetTransformTypeEnum}
     */
    private String type;
    /**
     * 轉換指令碼，與 AJ-Report 的 transform_script 同名，資料集匯入匯出也用 transformScript 鍵。按 {@link #type} 區分：
     *
     * 1. js：JS 指令碼，入口函式 dataTransform
     * 2. javaBean：Groovy 指令碼
     * 3. dict：AJ 原版的欄位對映 JSON，格式為 {欄位: {鍵: 顯示值}}，例如 {"status":{"0":"禁用","1":"啟用"}}；
     *    這是報表自己的轉換配置，不讀取宿主 system 字典
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String transformScript;
    /**
     * 執行階段：前置處理、後置轉換；儲存時空白按後置寫入，舊資料由列預設值補為後置
     *
     * 列舉 {@link AjDataSetTransformStageEnum}
     */
    private String stage;
    /**
     * 排序，升序依次執行；前置、後置各自按排序執行
     */
    private Integer sort;

}
