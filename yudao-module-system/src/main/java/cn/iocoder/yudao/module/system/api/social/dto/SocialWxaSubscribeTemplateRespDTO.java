package cn.iocoder.yudao.module.system.api.social.dto;

import lombok.Data;


/**
 * 小程式訂閱訊息模版 Response DTO
 *
 * @author HUIHUI
 */
@Data
public class SocialWxaSubscribeTemplateRespDTO {

    /**
     * 模版編號
     */
    private String id;

    /**
     * 模版標題
     */
    private String title;

    /**
     * 模版內容
     */
    private String content;

    /**
     * 模板內容示例
     */
    private String example;

    /**
     * 模版型別
     *
     * 2：為一次性訂閱
     * 3：為長期訂閱
     */
    private Integer type;

}
