package cn.iocoder.yudao.module.system.api.logger.dto;

import org.dromara.core.trans.anno.Trans;
import org.dromara.core.trans.constant.TransType;
import org.dromara.core.trans.vo.VO;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系統操作日誌 Resp DTO
 *
 * @author HUIHUI
 */
@Data
public class OperateLogRespDTO implements VO {

    /**
     * 日誌編號
     */
    private Long id;
    /**
     * 鏈路追蹤編號
     */
    private String traceId;
    /**
     * 使用者編號
     */
    @Trans(type = TransType.SIMPLE, targetClassName = "cn.iocoder.yudao.module.system.dal.dataobject.user.AdminUserDO",
            fields = "nickname", ref = "userName")
    private Long userId;
    /**
     * 使用者名稱
     */
    private String userName;
    /**
     * 使用者型別
     */
    private Integer userType;
    /**
     * 操作模組型別
     */
    private String type;
    /**
     * 操作名
     */
    private String subType;
    /**
     * 操作模組業務編號
     */
    private Long bizId;
    /**
     * 操作內容
     */
    private String action;
    /**
     * 拓展欄位
     */
    private String extra;

    /**
     * 請求方法名
     */
    private String requestMethod;
    /**
     * 請求地址
     */
    private String requestUrl;
    /**
     * 使用者 IP
     */
    private String userIp;
    /**
     * 瀏覽器 UA
     */
    private String userAgent;

    /**
     * 建立時間
     */
    private LocalDateTime createTime;

}
