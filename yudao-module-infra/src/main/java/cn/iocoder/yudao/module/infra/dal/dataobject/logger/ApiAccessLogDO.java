package cn.iocoder.yudao.module.infra.dal.dataobject.logger;

import cn.iocoder.yudao.framework.apilog.core.enums.OperateTypeEnum;
import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.mybatis.core.dataobject.BaseDO;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.*;

import java.time.LocalDateTime;

/**
 * API 存取日誌
 *
 * @author 芋道原始碼
 */
@TableName("infra_api_access_log")
@KeySequence(value = "infra_api_access_log_seq")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiAccessLogDO extends BaseDO {

    /**
     * {@link #requestParams} 的最大長度
     */
    public static final Integer REQUEST_PARAMS_MAX_LENGTH = 8000;

    /**
     * {@link #resultMsg} 的最大長度
     */
    public static final Integer RESULT_MSG_MAX_LENGTH = 512;

    /**
     * 編號
     */
    @TableId
    private Long id;
    /**
     * 鏈路追蹤編號
     *
     * 一般來說，透過鏈路追蹤編號，可以將存取日誌，錯誤日誌，鏈路追蹤日誌，logger 列印日誌等，結合在一起，從而進行排錯。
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
     * 應用名
     *
     * 目前讀取 `spring.application.name` 設定項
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
     * 響應結果
     */
    private String responseBody;
    /**
     * 使用者 IP
     */
    private String userIp;
    /**
     * 瀏覽器 UA
     */
    private String userAgent;

    // ========== 執行相關欄位 ==========

    /**
     * 操作模組
     */
    private String operateModule;
    /**
     * 操作名
     */
    private String operateName;
    /**
     * 操作分類
     *
     * 列舉 {@link OperateTypeEnum}
     */
    private Integer operateType;

    /**
     * 開始請求時間
     */
    private LocalDateTime beginTime;
    /**
     * 結束請求時間
     */
    private LocalDateTime endTime;
    /**
     * 執行時長，單位：毫秒
     */
    private Integer duration;

    /**
     * 結果碼
     *
     * 目前使用的 {@link CommonResult#getCode()} 屬性
     */
    private Integer resultCode;
    /**
     * 結果提示
     *
     * 目前使用的 {@link CommonResult#getMsg()} 屬性
     */
    private String resultMsg;

}
