package cn.iocoder.yudao.framework.common.util.number;

import cn.hutool.core.math.Money;
import cn.hutool.core.util.NumberUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 金額工具類
 *
 * @author 芋道原始碼
 */
public class MoneyUtils {

    /**
     * 金額的小數位數
     */
    private static final int PRICE_SCALE = 2;

    /**
     * 百分比對應的 BigDecimal 物件
     */
    public static final BigDecimal PERCENT_100 = BigDecimal.valueOf(100);

    /**
     * 計算百分比金額，四捨五入
     *
     * @param price 金額
     * @param rate  百分比，例如說 56.77% 則傳入 56.77
     * @return 百分比金額
     */
    public static Integer calculateRatePrice(Integer price, Double rate) {
        return calculateRatePrice(price, rate, 0, RoundingMode.HALF_UP).intValue();
    }

    /**
     * 計算百分比金額，向下傳入
     *
     * @param price 金額
     * @param rate  百分比，例如說 56.77% 則傳入 56.77
     * @return 百分比金額
     */
    public static Integer calculateRatePriceFloor(Integer price, Double rate) {
        return calculateRatePrice(price, rate, 0, RoundingMode.FLOOR).intValue();
    }

    /**
     * 計算百分比金額
     *
     * @param price   金額（單位分）
     * @param count   數量
     * @param percent 折扣（單位分），列如 60.2%，則傳入 6020
     * @return 商品總價
     */
    public static Integer calculator(Integer price, Integer count, Integer percent) {
        price = price * count;
        if (percent == null) {
            return price;
        }
        return MoneyUtils.calculateRatePriceFloor(price, (double) (percent / 100));
    }

    /**
     * 計算百分比金額
     *
     * @param price        金額
     * @param rate         百分比，例如說 56.77% 則傳入 56.77
     * @param scale        保留小數位數
     * @param roundingMode 舍入模式
     */
    public static BigDecimal calculateRatePrice(Number price, Number rate, int scale, RoundingMode roundingMode) {
        return NumberUtil.toBigDecimal(price).multiply(NumberUtil.toBigDecimal(rate)) // 乘以
                .divide(BigDecimal.valueOf(100), scale, roundingMode); // 除以 100
    }

    /**
     * 分轉元
     *
     * @param fen 分
     * @return 元
     */
    public static BigDecimal fenToYuan(int fen) {
        return new Money(0, fen).getAmount();
    }

    /**
     * 分轉元（字串）
     *
     * 例如說 fen 為 1 時，則結果為 0.01
     *
     * @param fen 分
     * @return 元
     */
    public static String fenToYuanStr(int fen) {
        return new Money(0, fen).toString();
    }

    /**
     * 格式化金額，預設進行四捨五入
     *
     * 位數：{@link #PRICE_SCALE}。金額為空時，按 0 處理。
     *
     * @param price 金額
     * @return 格式化後的金額
     */
    public static BigDecimal priceScale(BigDecimal price) {
        return (price == null ? BigDecimal.ZERO : price).setScale(PRICE_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * 金額相加，預設進行四捨五入
     *
     * 位數：{@link #PRICE_SCALE}。忽略空金額，沒有有效金額時返回 0。
     *
     * @param prices 金額陣列
     * @return 金額相加結果
     */
    public static BigDecimal priceAdd(BigDecimal... prices) {
        BigDecimal result = BigDecimal.ZERO;
        if (prices == null) {
            return priceScale(result);
        }
        for (BigDecimal price : prices) {
            if (price != null) {
                result = result.add(price);
            }
        }
        return priceScale(result);
    }

    /**
     * 金額相乘，預設進行四捨五入
     *
     * 位數：{@link #PRICE_SCALE}
     *
     * @param price 金額
     * @param count 數量
     * @return 金額相乘結果
     */
    public static BigDecimal priceMultiply(BigDecimal price, BigDecimal count) {
        if (price == null || count == null) {
            return null;
        }
        return priceScale(price.multiply(count));
    }

    /**
     * 金額相乘（百分比），預設進行四捨五入
     *
     * 位數：{@link #PRICE_SCALE}
     *
     * @param price  金額
     * @param percent 百分比
     * @return 金額相乘結果
     */
    public static BigDecimal priceMultiplyPercent(BigDecimal price, BigDecimal percent) {
        if (price == null || percent == null) {
            return null;
        }
        return price.multiply(percent).divide(PERCENT_100, PRICE_SCALE, RoundingMode.HALF_UP);
    }

}
