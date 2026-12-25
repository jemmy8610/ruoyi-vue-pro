package cn.iocoder.yudao.framework.desensitize.core.regex.handler;

import cn.iocoder.yudao.framework.common.util.spring.SpringExpressionUtils;
import cn.iocoder.yudao.framework.desensitize.core.base.handler.DesensitizationHandler;

import java.lang.annotation.Annotation;

/**
 * 正規表示式脫敏處理器抽象類，已實現通用的方法
 *
 * @author gaibu
 */
public abstract class AbstractRegexDesensitizationHandler<T extends Annotation>
        implements DesensitizationHandler<T> {

    @Override
    public String desensitize(String origin, T annotation) {
        // 1. 判斷是否禁用脫敏
        Object disable = SpringExpressionUtils.parseExpression(getDisable(annotation));
        if (Boolean.TRUE.equals(disable)) {
            return origin;
        }

        // 2. 執行脫敏
        String regex = getRegex(annotation);
        String replacer = getReplacer(annotation);
        return origin.replaceAll(regex, replacer);
    }

    /**
     * 取得註解上的 regex 引數
     *
     * @param annotation 註解資訊
     * @return 正規表示式
     */
    abstract String getRegex(T annotation);

    /**
     * 取得註解上的 replacer 引數
     *
     * @param annotation 註解資訊
     * @return 待替換的字串
     */
    abstract String getReplacer(T annotation);

}
