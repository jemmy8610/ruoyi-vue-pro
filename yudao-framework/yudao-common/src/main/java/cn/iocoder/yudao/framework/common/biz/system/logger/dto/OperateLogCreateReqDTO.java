package cn.iocoder.yudao.framework.common.biz.system.logger.dto;

import cn.iocoder.yudao.framework.common.enums.UserTypeEnum;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 系統操作日誌 Create Request DTO
 *
 * @author HUIHUI
 */
@Data
public class OperateLogCreateReqDTO {

    /**
     * 鏈路追蹤編號
     *
     * 一般來說，透過鏈路追蹤編號，可以將存取日誌，錯誤日誌，鏈路追蹤日誌，logger 列印日誌等，結合在一起，從而進行排錯。
     */
    private String traceId;
    /**
     * 使用者編號
     *
     * 關聯 MemberUserDO 的 id 屬性，或者 AdminUserDO 的 id 屬性
     */
    @NotNull(message = "使用者編號不能為空")
    private Long userId;
    /**
     * 使用者型別
     *
     * 關聯 {@link  UserTypeEnum}
     */
    @NotNull(message = "使用者型別不能為空")
    private Integer userType;
    /**
     * 操作模組型別
     */
    @NotEmpty(message = "操作模組型別不能為空")
    private String type;
    /**
     * 操作名
     */
    @NotEmpty(message = "操作名不能為空")
    private String subType;
    /**
     * 操作模組業務編號
     */
    @NotNull(message = "操作模組業務編號不能為空")
    private Long bizId;
    /**
     * 操作內容，記錄整個操作的明細
     * 例如說，修改編號為 1 的使用者資訊，將性別從男改成女，將姓名從芋道改成原始碼。
     */
    @NotEmpty(message = "操作內容不能為空")
    private String action;
    /**
     * 拓展欄位，有些複雜的業務，需要記錄一些欄位 ( JSON 格式 )
     * 例如說，記錄訂單編號，{ orderId: "1"}
     */
    private String extra;

    /**
     * 請求方法名
     */
    @NotEmpty(message = "請求方法名不能為空")
    private String requestMethod;
    /**
     * 請求地址
     */
    @NotEmpty(message = "請求地址不能為空")
    private String requestUrl;
    /**
     * 使用者 IP
     */
    @NotEmpty(message = "使用者 IP 不能為空")
    private String userIp;
    /**
     * 瀏覽器 UA
     */
    @NotEmpty(message = "瀏覽器 UA 不能為空")
    private String userAgent;

}
