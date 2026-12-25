package cn.iocoder.yudao.framework.desensitize.core.slider.handler;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.util.spring.SpringExpressionUtils;
import cn.iocoder.yudao.framework.desensitize.core.base.handler.DesensitizationHandler;

import java.lang.annotation.Annotation;

/**
 * 滑動脫敏處理器抽象類，已實現通用的方法
 *
 * @author gaibu
 */
public abstract class AbstractSliderDesensitizationHandler<T extends Annotation>
        implements DesensitizationHandler<T> {

    @Override
    public String desensitize(String origin, T annotation) {
        // 1. 判斷是否禁用脫敏
        Object disable = SpringExpressionUtils.parseExpression(getDisable(annotation));
        if (Boolean.TRUE.equals(disable)) {
            return origin;
        }

        // 2. 執行脫敏
        int prefixKeep = getPrefixKeep(annotation);
        int suffixKeep = getSuffixKeep(annotation);
        String replacer = getReplacer(annotation);
        int length = origin.length();
        int interval = length - prefixKeep - suffixKeep;

        // 情況一：原始字串長度小於等於前字尾保留字串長度，則原始字串全部替換
        if (interval <= 0) {
            return buildReplacerByLength(replacer, length);
        }

        // 情況二：原始字串長度大於前字尾保留字串長度，則替換中間字串
        return origin.substring(0, prefixKeep) +
                buildReplacerByLength(replacer, interval) +
                origin.substring(prefixKeep + interval);
    }

    /**
     * 根據長度迴圈構建替換符
     *
     * @param replacer 替換符
     * @param length   長度
     * @return 構建後的替換符
     */
    private String buildReplacerByLength(String replacer, int length) {
        return StrUtil.repeat(replacer, length);
    }

    /**
     * 字首保留長度
     *
     * @param annotation 註解資訊
     * @return 字首保留長度
     */
    abstract Integer getPrefixKeep(T annotation);

    /**
     * 字尾保留長度
     *
     * @param annotation 註解資訊
     * @return 字尾保留長度
     */
    abstract Integer getSuffixKeep(T annotation);

    /**
     * 替換符
     *
     * @param annotation 註解資訊
     * @return 替換符
     */
    abstract String getReplacer(T annotation);

}
