package cn.iocoder.yudao.module.member.dal.dataobject.point;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.module.member.enums.point.MemberPointBizTypeEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 使用者積分記錄 DO
 *
 * @author QingX
 */
@TableName("member_point_record")
@KeySequence("member_point_record_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MemberPointRecordDO extends BaseDO {

    /**
     * 自增主鍵
     */
    @TableId
    private Long id;
    /**
     * 使用者編號
     *
     * 對應 MemberUserDO 的 id 屬性
     */
    private Long userId;

    /**
     * 業務編碼
     */
    private String bizId;
    /**
     * 業務型別
     *
     * 列舉 {@link MemberPointBizTypeEnum}
     */
    private Integer bizType;

    /**
     * 積分標題
     */
    private String title;
    /**
     * 積分描述
     */
    private String description;

    /**
     * 變動積分
     *
     * 1、正數表示獲得積分
     * 2、負數表示消耗積分
     */
    private Integer point;
    /**
     * 變動後的積分
     */
    private Integer totalPoint;

}
