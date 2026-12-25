package cn.iocoder.yudao.module.member.dal.dataobject.group;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 使用者分組 DO
 *
 * @author owen
 */
@TableName("member_group")
@KeySequence("member_group_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MemberGroupDO extends BaseDO {

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 名稱
     */
    private String name;
    /**
     * 備註
     */
    private String remark;
    /**
     * 狀態
     * <p>
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;

}
