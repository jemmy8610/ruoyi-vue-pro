package cn.iocoder.yudao.module.infra.dal.dataobject.demo.demo03;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 學生課程 DO
 *
 * @author 芋道原始碼
 */
@TableName("yudao_demo03_course")
@KeySequence("yudao_demo03_course_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Demo03CourseDO extends BaseDO {

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 學生編號
     */
    private Long studentId;
    /**
     * 名字
     */
    private String name;
    /**
     * 分數
     */
    private Integer score;

}