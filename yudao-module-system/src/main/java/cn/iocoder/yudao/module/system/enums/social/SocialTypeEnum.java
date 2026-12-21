package cn.iocoder.yudao.module.system.enums.social;

import cn.hutool.core.util.ArrayUtil;
import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * 社交平臺的型別列舉
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum SocialTypeEnum implements ArrayValuable<Integer> {

    /**
     * Gitee
     *
     * @see <a href="https://gitee.com/api/v5/oauth_doc#/">接入文件</a>
     */
    GITEE(10, "GITEE"),
    /**
     * 釘釘
     *
     * 使用新版登入，對應 JustAuth 的 DINGTALK_V2，相關反饋：https://t.zsxq.com/QY7xI
     *
     * @see <a href="https://open.dingtalk.com/document/app/obtain-identity-credentials">接入文件</a>
     */
    DINGTALK(20, "DINGTALK_V2"),

    /**
     * 企業微信
     *
     * @see <a href="https://xkcoding.com/2019/08/06/use-justauth-integration-wechat-enterprise.html">接入文件</a>
     */
    WECHAT_ENTERPRISE(30, "WECHAT_ENTERPRISE"),
    /**
     * 微信公眾平臺 - 移動端 H5
     *
     * @see <a href="https://www.cnblogs.com/juewuzhe/p/11905461.html">接入文件</a>
     */
    WECHAT_MP(31, "WECHAT_MP"),
    /**
     * 微信開放平臺 - 網站應用 PC 端掃碼授權登入
     *
     * @see <a href="https://justauth.wiki/guide/oauth/wechat_open/#_2-申請開發者資質認證">接入文件</a>
     */
    WECHAT_OPEN(32, "WECHAT_OPEN"),
    /**
     * 微信小程式
     *
     * @see <a href="https://developers.weixin.qq.com/miniprogram/dev/framework/open-ability/login.html">接入文件</a>
     */
    WECHAT_MINI_PROGRAM(34, "WECHAT_MINI_PROGRAM"),
    /**
     * 支付寶小程式
     *
     * @see <a href="https://opendocs.alipay.com/mini/05dxgc?pathHash=1a3ecb13">接入文件</a>
     */
    ALIPAY_MINI_PROGRAM(40, "ALIPAY"),

    /**
     * QQ 互聯 - 網站應用授權登入
     *
     * @see <a href="https://wiki.connect.qq.com/準備工作_oauth2-0">接入文件</a>
     */
    QQ(50, "QQ"),
    /**
     * 微博 - 網站應用授權登入
     *
     * @see <a href="https://open.weibo.com/wiki/授權機制說明">接入文件</a>
     */
    WEIBO(60, "WEIBO"),
    ;

    public static final Integer[] ARRAYS = Arrays.stream(values()).map(SocialTypeEnum::getType).toArray(Integer[]::new);

    /**
     * 型別
     */
    private final Integer type;
    /**
     * 型別的標識
     */
    private final String source;

    @Override
    public Integer[] array() {
        return ARRAYS;
    }

    public static SocialTypeEnum valueOfType(Integer type) {
        return ArrayUtil.firstMatch(o -> o.getType().equals(type), values());
    }

}
