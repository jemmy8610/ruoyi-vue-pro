package cn.iocoder.yudao.module.system.dal.dataobject.logger;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.module.system.enums.logger.LoginLogTypeEnum;
import cn.iocoder.yudao.module.system.enums.logger.LoginResultEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 登入日誌表
 *
 * 注意，包括登入和登出兩種行為
 *
 * @author 芋道原始碼
 */
@TableName("system_login_log")
@KeySequence("system_login_log_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
public class LoginLogDO extends BaseDO {

    /**
     * 日誌主鍵
     */
    private Long id;
    /**
     * 日誌型別
     *
     * 列舉 {@link LoginLogTypeEnum}
     */
    private Integer logType;
    /**
     * 鏈路追蹤編號
     */
    private String traceId;
    /**
     * 使用者編號
     */
    private Long userId;
    /**
     * 使用者型別
     *
     * 列舉 {@link UserTypeEnum}
     */
    private Integer userType;
    /**
     * 使用者帳號
     *
     * 冗餘，因為帳號可以變更
     */
    private String username;
    /**
     * 登入結果
     *
     * 列舉 {@link LoginResultEnum}
     */
    private Integer result;
    /**
     * 使用者 IP
     */
    private String userIp;
    /**
     * 瀏覽器 UA
     */
    private String userAgent;

}
