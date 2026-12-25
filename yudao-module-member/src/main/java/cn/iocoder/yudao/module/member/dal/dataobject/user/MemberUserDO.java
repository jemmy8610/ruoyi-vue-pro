package cn.iocoder.yudao.module.member.dal.dataobject.user;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.enums.TerminalEnum;
import cn.iocoder.yudao.framework.ip.core.Area;
import cn.iocoder.yudao.framework.mybatis.core.type.LongListTypeHandler;
import cn.iocoder.yudao.framework.tenant.core.db.TenantBaseDO;
import cn.iocoder.yudao.module.member.dal.dataobject.group.MemberGroupDO;
import cn.iocoder.yudao.module.member.dal.dataobject.level.MemberLevelDO;
import cn.iocoder.yudao.module.system.enums.common.SexEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 會員使用者 DO
 *
 * uk_mobile 索引：基於 {@link #mobile} 欄位
 *
 * @author 芋道原始碼
 */
@TableName(value = "member_user", autoResultMap = true)
@KeySequence("member_user_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MemberUserDO extends TenantBaseDO {

    // ========== 帳號資訊 ==========

    /**
     * 使用者ID
     */
    @TableId
    private Long id;
    /**
     * 手機
     */
    private String mobile;
    /**
     * 信箱
     */
    private String email;
    /**
     * 加密後的密碼
     *
     * 因為目前使用 {@link BCryptPasswordEncoder} 加密器，所以無需自己處理 salt 鹽
     */
    private String password;
    /**
     * 帳號狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;
    /**
     * 註冊 IP
     */
    private String registerIp;
    /**
     * 註冊終端
     * 列舉 {@link TerminalEnum}
     */
    private Integer registerTerminal;
    /**
     * 最後登入IP
     */
    private String loginIp;
    /**
     * 最後登入時間
     */
    private LocalDateTime loginDate;

    // ========== 基礎資訊 ==========

    /**
     * 使用者暱稱
     */
    private String nickname;
    /**
     * 個人簡介
     */
    private String introduction;
    /**
     * 使用者頭像
     */
    private String avatar;

    /**
     * 真實名字
     */
    private String name;
    /**
     * 性別
     *
     * 列舉 {@link SexEnum}
     */
    private Integer sex;
    /**
     * 出生日期
     */
    private LocalDateTime birthday;
    /**
     * 所在地
     *
     * 關聯 {@link Area#getId()} 欄位
     */
    private Integer areaId;
    /**
     * 使用者備註
     */
    private String mark;

    // ========== 其它資訊 ==========

    /**
     * 積分
     */
    private Integer point;
    // TODO 瘋狂：增加一個 totalPoint；個人資訊介面要返回

    /**
     * 會員標籤列表，以逗號分隔
     */
    @TableField(typeHandler = LongListTypeHandler.class)
    private List<Long> tagIds;

    /**
     * 會員層級編號
     *
     * 關聯 {@link MemberLevelDO#getId()} 欄位
     */
    private Long levelId;
    /**
     * 會員經驗
     */
    private Integer experience;
    /**
     * 使用者分組編號
     *
     * 關聯 {@link MemberGroupDO#getId()} 欄位
     */
    private Long groupId;

}
