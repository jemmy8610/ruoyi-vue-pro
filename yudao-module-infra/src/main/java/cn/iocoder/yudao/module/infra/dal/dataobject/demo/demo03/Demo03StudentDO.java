package cn.iocoder.yudao.module.infra.dal.dataobject.demo.demo03;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 學生 DO
 *
 * @author 芋道原始碼
 */
@TableName("yudao_demo03_student")
@KeySequence("yudao_demo03_student_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Demo03StudentDO extends BaseDO {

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
     * 性別
     *
     * 列舉 {@link TODO system_user_sex 對應的類}
     */
    private Integer sex;
    /**
     * 出生日期
     */
    private LocalDateTime birthday;
    /**
     * 簡介
     */
    private String description;

}