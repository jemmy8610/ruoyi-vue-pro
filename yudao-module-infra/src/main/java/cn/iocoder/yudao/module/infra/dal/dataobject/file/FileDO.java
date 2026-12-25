package cn.iocoder.yudao.module.infra.dal.dataobject.file;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 檔案表
 * 每次檔案上傳，都會記錄一條記錄到該表中
 *
 * @author 芋道原始碼
 */
@TableName("infra_file")
@KeySequence("infra_file_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TenantIgnore
public class FileDO extends BaseDO {

    /**
     * 編號，資料庫自增
     */
    private Long id;
    /**
     * 配置編號
     *
     * 關聯 {@link FileConfigDO#getId()}
     */
    private Long configId;
    /**
     * 原檔名
     */
    private String name;
    /**
     * 路徑，即檔名
     */
    private String path;
    /**
     * 訪問地址
     */
    private String url;
    /**
     * 檔案的 MIME 型別，例如 "application/octet-stream"
     */
    private String type;
    /**
     * 檔案大小
     */
    private Long size;

}
