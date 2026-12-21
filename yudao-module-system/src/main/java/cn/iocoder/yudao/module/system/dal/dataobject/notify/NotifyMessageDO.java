package cn.iocoder.yudao.module.system.dal.dataobject.notify;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.Jackson3TypeHandler;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 站內信 DO
 *
 * @author xrcoder
 */
@TableName(value = "system_notify_message", autoResultMap = true)
@KeySequence("system_notify_message_seq") // 用於 Oracle、PostgreSQL、Kingbase、DB2、H2 資料庫的主鍵自增。如果是 MySQL 等資料庫，可不寫。
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotifyMessageDO extends BaseDO {

    /**
     * 站內信編號，自增
     */
    @TableId
    private Long id;
    /**
     * 使用者編號
     *
     * 關聯 MemberUserDO 的 id 欄位、或者 AdminUserDO 的 id 欄位
     */
    private Long userId;
    /**
     * 使用者型別
     *
     * 列舉 {@link UserTypeEnum}
     */
    private Integer userType;

    // ========= 模板相關欄位 =========

    /**
     * 模版編號
     *
     * 關聯 {@link NotifyTemplateDO#getId()}
     */
    private Long templateId;
    /**
     * 模版編碼
     *
     * 關聯 {@link NotifyTemplateDO#getCode()}
     */
    private String templateCode;
    /**
     * 模版型別
     *
     * 冗餘 {@link NotifyTemplateDO#getType()}
     */
    private Integer templateType;
    /**
     * 模版傳送人名稱
     *
     * 冗餘 {@link NotifyTemplateDO#getNickname()}
     */
    private String templateNickname;
    /**
     * 模版內容
     *
     * 基於 {@link NotifyTemplateDO#getContent()} 格式化後的內容
     */
    private String templateContent;
    /**
     * 模版引數
     *
     * 基於 {@link NotifyTemplateDO#getParams()} 輸入後的引數
     */
    @TableField(typeHandler = Jackson3TypeHandler.class)
    private Map<String, Object> templateParams;

    // ========= 讀取相關欄位 =========

    /**
     * 是否已讀
     */
    private Boolean readStatus;
    /**
     * 閱讀時間
     */
    private LocalDateTime readTime;

}
