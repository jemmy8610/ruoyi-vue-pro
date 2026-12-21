package cn.iocoder.yudao.module.system.dal.dataobject.mail;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.Jackson3TypeHandler;
import lombok.Data;

import java.util.List;

/**
 * 郵件模版 DO
 *
 * @author wangjingyi
 * @since 2022-03-21
 */
@TableName(value = "system_mail_template", autoResultMap = true)
@KeySequence("system_mail_template_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@TenantIgnore
public class MailTemplateDO extends BaseDO {

    /**
     * 主鍵
     */
    private Long id;
    /**
     * 模版名稱
     */
    private String name;
    /**
     * 模版編號
     */
    private String code;
    /**
     * 傳送的郵箱帳號編號
     *
     * 關聯 {@link MailAccountDO#getId()}
     */
    private Long accountId;

    /**
     * 傳送人名稱
     */
    private String nickname;
    /**
     * 標題
     */
    private String title;
    /**
     * 內容
     */
    private String content;
    /**
     * 引數陣列(自動根據內容生成)
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private List<String> params;
    /**
     * 狀態
     *
     * 列舉 {@link CommonStatusEnum}
     */
    private Integer status;
    /**
     * 備註
     */
    private String remark;

}
