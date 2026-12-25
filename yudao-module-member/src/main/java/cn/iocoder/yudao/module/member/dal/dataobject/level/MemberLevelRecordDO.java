package cn.iocoder.yudao.module.member.dal.dataobject.level;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.module.member.dal.dataobject.user.MemberUserDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 會員等級記錄 DO
 *
 * 使用者每次等級發生變更時，記錄一條日誌
 *
 * @author owen
 */
@TableName("member_level_record")
@KeySequence("member_level_record_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MemberLevelRecordDO extends BaseDO {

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
     * 等級編號
     *
     * 關聯 {@link MemberLevelDO#getId()} 欄位
     */
    private Long levelId;
    /**
     * 會員等級
     *
     * 冗餘 {@link MemberLevelDO#getLevel()} 欄位
     */
    private Integer level;
    /**
     * 享受折扣
     */
    private Integer discountPercent;
    /**
     * 升級經驗
     */
    private Integer experience;
    /**
     * 會員此時的經驗
     */
    private Integer userExperience;
    /**
     * 備註
     */
    private String remark;
    /**
     * 描述
     */
    private String description;

}
