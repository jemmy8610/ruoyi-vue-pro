package cn.iocoder.yudao.module.member.dal.dataobject.level;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.module.member.dal.dataobject.user.MemberUserDO;
import cn.iocoder.yudao.module.member.enums.MemberExperienceBizTypeEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 會員經驗記錄 DO
 *
 * @author owen
 */
@TableName("member_experience_record")
@KeySequence("member_experience_record_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MemberExperienceRecordDO extends BaseDO {

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 使用者編號
     *
     * 關聯 {@link MemberUserDO#getId()} 欄位
     */
    private Long userId;
    /**
     * 業務型別
     * <p>
     * 列舉 {@link MemberExperienceBizTypeEnum}
     */
    private Integer bizType;
    /**
     * 業務編號
     */
    private String bizId;
    /**
     * 標題
     */
    private String title;
    /**
     * 描述
     */
    private String description;
    /**
     * 經驗
     */
    private Integer experience;
    /**
     * 變更後的經驗
     */
    private Integer totalExperience;

}
