package cn.iocoder.yudao.module.member.dal.dataobject.signin;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 簽到記錄 DO
 *
 * @author 芋道原始碼
 */
@TableName("member_sign_in_record")
@KeySequence("member_sign_in_record_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MemberSignInRecordDO extends BaseDO {

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 簽到使用者
     */
    private Long userId;
    /**
     * 第幾天簽到
     */
    private Integer day;
    /**
     * 簽到的積分
     */
    private Integer point;
    /**
     * 簽到的經驗
     */
    private Integer experience;

}
