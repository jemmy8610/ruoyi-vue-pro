package cn.iocoder.yudao.module.report.dal.dataobject.goview;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * GoView 專案表
 *
 * 每個大屏圖示，對應一個專案
 *
 * @author 芋道原始碼
 */
@TableName(value = "report_go_view_project", autoResultMap = true)
@KeySequence("report_go_view_project_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GoViewProjectDO extends BaseDO {

    /**
     * 編號，資料庫自增
     */
    @TableId
    private Long id;
    /**
     * 專案名稱
     */
    private String name;
    /**
     * 預覽圖片 URL
     */
    private String picUrl;
    /**
     * 報表內容
     *
     * JSON 配置，使用字串儲存
     */
    private String content;
    /**
     * 釋出狀態
     *
     * 0 - 已釋出
     * 1 - 未釋出
     *
     * 列舉 {@link cn.iocoder.yudao.framework.common.enums.CommonStatusEnum}
     */
    private Integer status;
    /**
     * 專案備註
     */
    private String remark;
}
