package cn.iocoder.yudao.module.member.dal.dataobject.address;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

/**
 * 使用者收件地址 DO
 *
 * @author 芋道原始碼
 */
@TableName("member_address")
@KeySequence("member_address_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MemberAddressDO extends BaseDO {

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 使用者編號
     */
    private Long userId;
    /**
     * 收件人名稱
     */
    private String name;
    /**
     * 手機號碼
     */
    private String mobile;
    /**
     * 地區編號
     */
    private Long areaId;
    /**
     * 收件詳細地址
     */
    private String detailAddress;
    /**
     * 是否預設
     *
     * true - 預設收件地址
     */
    private Boolean defaultStatus;

}
