package cn.iocoder.yudao.framework.tracer.core.annotation;

import java.lang.annotation.*;

/**
 * 列印業務編號 / 業務型別註解
 *
 * 使用時，需要設定 SkyWalking OAP Server 的 application.yaml 設定檔，修改 SW_SEARCHABLE_TAG_KEYS 設定項，
 * 增加 biz.type 和 biz.id 兩值，然後重啟 SkyWalking OAP Server 伺服器。
 *
 * @author 麻薯
 */
@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Inherited
public @interface BizTrace {

    /**
     * 業務編號 tag 名
     */
    String ID_TAG = "biz.id";
    /**
     * 業務型別 tag 名
     */
    String TYPE_TAG = "biz.type";

    /**
     * @return 操作名
     */
    String operationName() default "";

    /**
     * @return 業務編號
     */
    String id();

    /**
     * @return 業務型別
     */
    String type();

}
