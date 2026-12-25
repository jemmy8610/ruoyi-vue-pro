package cn.iocoder.yudao.module.system.dal.dataobject.mail;

import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 信箱帳號 DO
 *
 * 用途：配置傳送信箱的帳號
 *
 * @author wangjingyi
 * @since 2022-03-21
 */
@TableName(value = "system_mail_account", autoResultMap = true)
@KeySequence("system_mail_account_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@TenantIgnore
public class MailAccountDO extends BaseDO {

    /**
     * 主鍵
     */
    @TableId
    private Long id;
    /**
     * 信箱
     */
    private String mail;

    /**
     * 使用者名稱
     */
    private String username;
    /**
     * 密碼
     */
    private String password;
    /**
     * SMTP 伺服器域名
     */
    private String host;
    /**
     * SMTP 伺服器埠
     */
    private Integer port;
    /**
     * 是否開啟 SSL
     */
    private Boolean sslEnable;
    /**
     * 是否開啟 STARTTLS
     */
    private Boolean starttlsEnable;
    /**
     * SMTP 讀取超時，單位：毫秒
     *
     * 0 表示不限制
     */
    private Integer timeout = 0;

}
