package cn.iocoder.yudao.framework.desensitize.core.base.handler;

import cn.hutool.core.util.ReflectUtil;

import java.lang.annotation.Annotation;

/**
 * 脫敏處理器介面
 *
 * @author gaibu
 */
public interface DesensitizationHandler<T extends Annotation> {

    /**
     * 脫敏
     *
     * @param origin     原始字串
     * @param annotation 註解資訊
     * @return 脫敏後的字串
     */
    String desensitize(String origin, T annotation);

    /**
     * 是否禁用脫敏的 Spring EL 表示式
     *
     * 如果返回 true 則跳過脫敏
     *
     * @param annotation 註解資訊
     * @return 是否禁用脫敏的 Spring EL 表示式
     */
    default String getDisable(T annotation) {
        // 約定：預設就是 enable() 屬性。如果不符合，子類重寫
        try {
            return (String) ReflectUtil.invoke(annotation, "disable");
        } catch (Exception ex) {
            return "";
        }
    }

}
