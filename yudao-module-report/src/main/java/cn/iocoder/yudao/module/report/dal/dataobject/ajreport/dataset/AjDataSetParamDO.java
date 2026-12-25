package cn.iocoder.yudao.module.report.dal.dataobject.ajreport.dataset;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * AJ 資料集查詢引數 DO
 *
 * 獨立子表：取數、預覽、設計器按資料集編碼查詢引數，驗證指令碼單獨做許可權判斷；
 * 隨資料集儲存：按編號和庫裡的比對，匹配的修改、其餘新增、提交裡沒有的邏輯刪除，排序按提交順序重排；
 * 沒有狀態、版本號，由資料集的版本號保護
 *
 * @author 芋道原始碼
 */
@TableName("report_aj_data_set_param")
@KeySequence("report_aj_data_set_param_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AjDataSetParamDO extends BaseDO {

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
     * 引數名，對應 SQL 裡的 ${引數名}，也是取數時 contextData 的鍵
     */
    private String name;
    /**
     * 引數描述
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;
    /**
     * 引數型別，例如 int
     *
     * 頁面可手工輸入其他值，保持開放字串；取數只認 sql：驗證指令碼的返回值作為 SQL 片段拼入（AjSqlTemplate），其餘型別不影響取數；
     * 帶驗證指令碼的引數改為或改離 sql 需要指令碼許可權
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String type;
    /**
     * 示例值，預覽取數和設計器的預設引數值
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sampleValue;
    /**
     * 是否必填
     */
    private Boolean required;
    /**
     * 驗證指令碼（JS），返回 true 表示透過，也可以返回轉換後的引數值
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String validationScript;
    /**
     * 排序，升序
     */
    private Integer sort;

}
