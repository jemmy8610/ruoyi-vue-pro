package cn.iocoder.yudao.module.report.dal.dataobject.ureport2;

import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * UReport2 報表範本 DO
 *
 * @author 芋道原始碼
 */
@TableName("report_ureport_file")
@KeySequence("report_ureport_file_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UReport2FileDO extends TenantBaseDO {

    /**
     * 編號，資料庫自增
     */
    @TableId
    private Long id;
    /**
     * 範本名稱，不包含儲存字首
     *
     * 例如說：demo.ureport.xml
     */
    private String name;
    /**
     * 範本內容，UReport2 的 XML 格式
     */
    @ToString.Exclude
    private String content;

}
