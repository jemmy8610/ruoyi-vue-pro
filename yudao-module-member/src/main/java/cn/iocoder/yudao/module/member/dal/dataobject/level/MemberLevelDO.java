package cn.iocoder.yudao.module.member.dal.dataobject.level;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 會員等級 DO
 *
 * 配置每個等級需要的經驗
 *
 * @author owen
 */
@TableName("member_level")
@KeySequence("member_level_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MemberLevelDO extends BaseDO {

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 等級名稱
     */
    private String name;
    /**
     * 等級
     */
    private Integer level;
    /**
     * 升級經驗
     */
    private Integer experience;
    /**
     * 享受折扣
     */
    private Integer discountPercent;

    /**
     * 等級圖示
     */
    private String icon;
    /**
     * 等級背景圖
     */
    private String backgroundUrl;
    /**
     * 狀態
     * <p>
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;

}
