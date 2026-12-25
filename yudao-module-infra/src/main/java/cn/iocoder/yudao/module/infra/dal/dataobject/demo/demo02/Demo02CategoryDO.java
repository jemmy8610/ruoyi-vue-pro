package cn.iocoder.yudao.module.infra.dal.dataobject.demo.demo02;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 示例分類 DO
 *
 * @author 芋道原始碼
 */
@TableName("yudao_demo02_category")
@KeySequence("yudao_demo02_category_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Demo02CategoryDO extends BaseDO {

    public static final Long PARENT_ID_ROOT = 0L;

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 名字
     */
    private String name;
    /**
     * 父級編號
     */
    private Long parentId;

}