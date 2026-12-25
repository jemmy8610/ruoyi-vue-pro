package cn.iocoder.yudao.framework.common.util.number;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 數字的工具類，補全 {@link cn.hutool.core.util.NumberUtil} 的功能
 *
 * @author 芋道原始碼
 */
public class NumberUtils {

    private static final Pattern FIRST_BIG_DECIMAL_PATTERN = Pattern.compile("-?\\d+(?:\\.\\d+)?");

    /**
     * 一百，用於百分數和比例計算
     */
    public static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    public static Long parseLong(String str) {
        return StrUtil.isNotEmpty(str) ? Long.valueOf(str) : null;
    }

    public static Integer parseInt(String str) {
        return StrUtil.isNotEmpty(str) ? Integer.valueOf(str) : null;
    }

    /**
     * 獲得數字，為 null 時返回 {@link BigDecimal#ZERO}
     *
     * @param value 數字
     * @return 數字
     */
    public static BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /**
     * 獲得數字去掉末尾 0 後的十進位制文字（{@link BigDecimal#toPlainString()}）的長度，含負號與小數點
     *
     * 按 precision、scale 計算，不實際展開文字：例如 1E+999999999 展開後約 1GB，這裡只返回長度；
     * 長度使用 long，scale 為 int 的上下界時也不會溢位
     *
     * @param value 數字，不能為 null
     * @return 十進位制文字的長度，例如 12.3400 為 5（12.34）、-0.05 為 5、0 為 1
     * @throws ArithmeticException 去掉末尾 0 後 scale 超出 int 範圍時
     */
    public static long getPlainStringLength(BigDecimal value) {
        BigDecimal number = value.stripTrailingZeros();
        long precision = number.precision();
        long scale = number.scale();
        long length = scale <= 0 ? precision - scale : scale >= precision ? scale + 2 : precision + 1;
        return number.signum() < 0 ? length + 1 : length;
    }

    /**
     * 從文字中解析首個數字
     *
     * @param text 文字
     * @return 數字；不存在時返回 {@link BigDecimal#ZERO}
     */
    public static BigDecimal parseFirstBigDecimal(String text) {
        if (StrUtil.isEmpty(text)) {
            return BigDecimal.ZERO;
        }
        String number = ReUtil.getGroup0(FIRST_BIG_DECIMAL_PATTERN, text.replace(",", ""));
        return NumberUtil.toBigDecimal(number);
    }

    public static boolean isAllNumber(List<String> values) {
        if (CollUtil.isEmpty(values)) {
            return false;
        }
        for (String value : values) {
            if (!NumberUtil.isNumber(value)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 透過經緯度取得地球上兩點之間的距離
     *
     * 參考 <<a href="https://gitee.com/dromara/hutool/blob/1caabb586b1f95aec66a21d039c5695df5e0f4c1/hutool-core/src/main/java/cn/hutool/core/util/DistanceUtil.java">DistanceUtil</a>> 實現，目前它已經被 hutool 刪除
     *
     * @param lat1 經度1
     * @param lng1 緯度1
     * @param lat2 經度2
     * @param lng2 緯度2
     * @return 距離，單位：千米
     */
    public static double getDistance(double lat1, double lng1, double lat2, double lng2) {
        double radLat1 = lat1 * Math.PI / 180.0;
        double radLat2 = lat2 * Math.PI / 180.0;
        double a = radLat1 - radLat2;
        double b = lng1 * Math.PI / 180.0 - lng2 * Math.PI / 180.0;
        double distance = 2 * Math.asin(Math.sqrt(Math.pow(Math.sin(a / 2), 2)
                + Math.cos(radLat1) * Math.cos(radLat2)
                * Math.pow(Math.sin(b / 2), 2)));
        distance = distance * 6378.137;
        distance = Math.round(distance * 10000d) / 10000d;
        return distance;
    }

    /**
     * 提供精確的乘法運算
     *
     * 和 hutool {@link NumberUtil#mul(BigDecimal...)} 的差別是，如果存在 null，則返回 null
     *
     * @param values 多個被乘值
     * @return 積
     */
    public static BigDecimal mul(BigDecimal... values) {
        for (BigDecimal value : values) {
            if (value == null) {
                return null;
            }
        }
        return NumberUtil.mul(values);
    }

    /**
     * 除法運算，結果保留兩位小數並四捨五入
     *
     * @param dividend 被除數，空值按 0 處理
     * @param divisor 除數，為空或 0 時返回 0
     * @return 商
     */
    public static Double div(Long dividend, Long divisor) {
        if (divisor == null || divisor == 0) {
            return 0D;
        }
        return BigDecimal.valueOf(dividend == null ? 0L : dividend)
                .divide(BigDecimal.valueOf(divisor), 2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    /**
     * 獲得整數型別 [minValue, maxValue] 範圍內的邊界：超出範圍時，鉗制到範圍內
     *
     * 例如說，int 型別下邊界 >= 3000000000 時，沒有滿足的值，返回 null；上邊界 <= 3000000000 時，鉗制為 <= Integer.MAX_VALUE
     *
     * @param value    邊界值，需已取整（下邊界向上取整、上邊界向下取整）
     * @param lower    是否為下邊界（>=），否則為上邊界（<=）
     * @param minValue 型別的最小值，需 minValue <= maxValue
     * @param maxValue 型別的最大值
     * @return 邊界；下邊界大於 maxValue、上邊界小於 minValue 時，該型別沒有滿足的值，返回 null
     */
    public static Long getIntegerBound(BigDecimal value, boolean lower, long minValue, long maxValue) {
        BigDecimal min = BigDecimal.valueOf(minValue);
        BigDecimal max = BigDecimal.valueOf(maxValue);
        if (lower ? NumberUtil.isGreater(value, max) : NumberUtil.isLess(value, min)) {
            return null;
        }
        return value.max(min).min(max).longValue();
    }

}
