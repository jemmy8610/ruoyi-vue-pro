package cn.iocoder.yudao.module.infra.dal.dataobject.logger;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import cn.iocoder.yudao.module.infra.enums.logger.ApiErrorLogProcessStatusEnum;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

import java.time.LocalDateTime;

/**
 * API 異常資料
 *
 * @author 芋道原始碼
 */
@TableName("infra_api_error_log")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@KeySequence(value = "infra_api_error_log_seq")
public class ApiErrorLogDO extends BaseDO {

    /**
     * {@link #requestParams} 的最大長度
     */
    public static final Integer REQUEST_PARAMS_MAX_LENGTH = 8000;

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
     * 鏈路追蹤編號
     *
     * 一般來說，透過鏈路追蹤編號，可以將存取日誌，錯誤日誌，鏈路追蹤日誌，logger 列印日誌等，結合在一起，從而進行排錯。
     */
    private String traceId;
    /**
     * 使用者型別
     *
     * 列舉 {@link UserTypeEnum}
     */
    private Integer userType;
    /**
     * 應用名
     *
     * 目前讀取 spring.application.name
     */
    private String applicationName;

    // ========== 請求相關欄位 ==========

    /**
     * 請求方法名
     */
    private String requestMethod;
    /**
     * 訪問地址
     */
    private String requestUrl;
    /**
     * 請求引數
     *
     * query: Query String
     * body: Quest Body
     */
    private String requestParams;
    /**
     * 使用者 IP
     */
    private String userIp;
    /**
     * 瀏覽器 UA
     */
    private String userAgent;

    // ========== 異常相關欄位 ==========

    /**
     * 異常發生時間
     */
    private LocalDateTime exceptionTime;
    /**
     * 異常名
     *
     * {@link Throwable#getClass()} 的類全名
     */
    private String exceptionName;
    /**
     * 異常導致的訊息
     *
     * {@link cn.hutool.core.exceptions.ExceptionUtil#getMessage(Throwable)}
     */
    private String exceptionMessage;
    /**
     * 異常導致的根訊息
     *
     * {@link cn.hutool.core.exceptions.ExceptionUtil#getRootCauseMessage(Throwable)}
     */
    private String exceptionRootCauseMessage;
    /**
     * 異常的棧軌跡
     *
     * {@link org.apache.commons.lang3.exception.ExceptionUtils#getStackTrace(Throwable)}
     */
    private String exceptionStackTrace;
    /**
     * 異常發生的類全名
     *
     * {@link StackTraceElement#getClassName()}
     */
    private String exceptionClassName;
    /**
     * 異常發生的類檔案
     *
     * {@link StackTraceElement#getFileName()}
     */
    private String exceptionFileName;
    /**
     * 異常發生的方法名
     *
     * {@link StackTraceElement#getMethodName()}
     */
    private String exceptionMethodName;
    /**
     * 異常發生的方法所在行
     *
     * {@link StackTraceElement#getLineNumber()}
     */
    private Integer exceptionLineNumber;

    // ========== 處理相關欄位 ==========

    /**
     * 處理狀態
     *
     * 列舉 {@link ApiErrorLogProcessStatusEnum}
     */
    private Integer processStatus;
    /**
     * 處理時間
     */
    private LocalDateTime processTime;
    /**
     * 處理使用者編號
     *
     * 關聯 cn.iocoder.yudao.adminserver.modules.system.dal.dataobject.user.SysUserDO.SysUserDO#getId()
     */
    private Long processUserId;

}
