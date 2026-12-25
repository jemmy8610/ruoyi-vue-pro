package cn.iocoder.yudao.module.infra.dal.dataobject.file;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.infra.framework.file.core.client.db.DBFileClient;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 檔案內容表
 *
 * 專門用於儲存 {@link DBFileClient} 的檔案內容
 *
 * @author 芋道原始碼
 */
@TableName("infra_file_content")
@KeySequence("infra_file_content_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TenantIgnore
public class FileContentDO extends BaseDO {

    /**
     * 編號，資料庫自增
     */
    @TableId
    private Long id;
    /**
     * 配置編號
     *
     * 關聯 {@link FileConfigDO#getId()}
     */
    private Long configId;
    /**
     * 路徑，即檔名
     */
    private String path;
    /**
     * 檔案內容
     */
    private byte[] content;

}
