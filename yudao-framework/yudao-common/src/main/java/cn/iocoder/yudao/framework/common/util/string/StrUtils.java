package cn.iocoder.yudao.framework.common.util.string;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.text.StrPool;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.pinyin.PinyinUtil;
import org.aspectj.lang.JoinPoint;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 字串工具類
 *
 * @author 芋道原始碼
 */
public class StrUtils {

    public static String maxLength(CharSequence str, int maxLength) {
        return StrUtil.maxLength(str, maxLength - 3); // -3 的原因，是該方法會補充 ... 恰好
    }

    /**
     * 給定字串是否以任何一個字串開始
     * 給定字串和集合為空都返回 false
     *
     * @param str      給定字串
     * @param prefixes 需要檢測的開始字串
     * @since 3.0.6
     */
    public static boolean startWithAny(String str, Collection<String> prefixes) {
        if (StrUtil.isEmpty(str) || CollUtil.isEmpty(prefixes)) {
            return false;
        }

        for (CharSequence suffix : prefixes) {
            if (StrUtil.startWith(str, suffix, false)) {
                return true;
            }
        }
        return false;
    }

    public static List<Long> splitToLong(String value, CharSequence separator) {
        long[] longs = StrUtil.splitToLong(value, separator);
        return Arrays.stream(longs).boxed().collect(Collectors.toList());
    }

    public static Set<Long> splitToLongSet(String value) {
        return splitToLongSet(value, StrPool.COMMA);
    }

    public static Set<Long> splitToLongSet(String value, CharSequence separator) {
        long[] longs = StrUtil.splitToLong(value, separator);
        return Arrays.stream(longs).boxed().collect(Collectors.toSet());
    }

    public static List<Integer> splitToInteger(String value, CharSequence separator) {
        int[] integers = StrUtil.splitToInt(value, separator);
        return Arrays.stream(integers).boxed().collect(Collectors.toList());
    }

    /**
     * 移除字串中，包含指定字串的行
     *
     * @param content 字串
     * @param sequence 包含的字串
     * @return 移除後的字串
     */
    public static String removeLineContains(String content, String sequence) {
        if (StrUtil.isEmpty(content) || StrUtil.isEmpty(sequence)) {
            return content;
        }
        return Arrays.stream(content.split("\n"))
                .filter(line -> !line.contains(sequence))
                .collect(Collectors.joining("\n"));
    }

    /**
     * 姓名脫敏：去除首尾空白後保留首字，其餘每個字替換為 *；單字姓名為首字加 *
     *
     * 例：「張三」→ "張*"、「歐陽娜娜」→ "歐***"、「張」→ "張*"
     *
     * @param name 姓名
     * @return 脫敏後的姓名；為空時返回空字串
     */
    public static String maskName(String name) {
        String value = StrUtil.trim(name);
        if (StrUtil.isEmpty(value)) {
            return "";
        }
        // 按碼點擷取首字，避免把生僻字等代理對拆開
        int firstEnd = value.offsetByCodePoints(0, 1);
        int restCount = value.codePointCount(firstEnd, value.length());
        return value.substring(0, firstEnd) + StrUtil.repeat('*', Math.max(restCount, 1));
    }

    /**
     * 轉小寫拼音，字之間以空格分隔，便於呼叫方按需拼接 / 取首字母 / 拼音搜尋
     *
     * 例：「老張」→ "lao zhang"、「ZhangSan」→ "zhangsan"
     * 英文 / 數字 / 符號原樣返回，空值返回 null
     *
     * 注意：底層依賴 hutool-extra 的 {@link PinyinUtil}，需要業務模組自行引入拼音引擎依賴
     * （pinyin4j / TinyPinyin / Bopomofo4j 任選其一），否則執行時會拋 NoClassDefFoundError
     *
     * @param str 字串
     * @return 拼音串（保留空格分隔）
     */
    public static String toPinyin(String str) {
        if (StrUtil.isBlank(str)) {
            return null;
        }
        return PinyinUtil.getPinyin(str);
    }

    /**
     * 拼接方法的引數
     *
     * 特殊：排除一些無法序列化的引數，如 ServletRequest、ServletResponse、MultipartFile
     *
     * @param joinPoint 連線點
     * @return 拼接後的引數
     */
    public static String joinMethodArgs(JoinPoint joinPoint) {
        Object[] args = joinPoint.getArgs();
        if (ArrayUtil.isEmpty(args)) {
            return "";
        }
        return ArrayUtil.join(args, ",", item -> {
            if (item == null) {
                return "";
            }
            // 討論可見：https://t.zsxq.com/XUJVk、https://t.zsxq.com/MnKcL
            String clazzName = item.getClass().getName();
            if (StrUtil.startWithAny(clazzName, "javax.servlet", "jakarta.servlet", "org.springframework.web")) {
                return "";
            }
            return item;
        });
    }

}
