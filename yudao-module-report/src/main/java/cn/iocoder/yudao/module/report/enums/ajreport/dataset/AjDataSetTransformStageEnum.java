package cn.iocoder.yudao.module.report.enums.ajreport.dataset;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * AJ-Report 資料集的資料轉換階段
 *
 * AJ 原版只有查詢後的結果轉換；前置處理參考 AJ-Report Pro 的 execute_type（before、after），取值相同
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum AjDataSetTransformStageEnum implements ArrayValuable<String> {

    /**
     * 前置處理：查詢前執行，輸入、輸出都是查詢引數；只支援 js、javaBean 指令碼
     */
    BEFORE("before", "前置處理"),
    /**
     * 後置轉換：查詢後轉換資料行，即 AJ 原版的資料轉換
     */
    AFTER("after", "後置轉換");

    /**
     * 全部階段值
     */
    public static final String[] ARRAYS = Arrays.stream(values()).map(AjDataSetTransformStageEnum::getStage).toArray(String[]::new);

    /**
     * 階段
     */
    private final String stage;
    /**
     * 名稱
     */
    private final String name;

    /**
     * 規範化階段：空白（舊資料、原版匯入的定義）按後置
     *
     * @param stage 階段，可為空
     * @return 階段；不是已知取值時為 null
     */
    public static AjDataSetTransformStageEnum of(String stage) {
        if (StrUtil.isBlank(stage)) {
            return AFTER;
        }
        return Arrays.stream(values()).filter(item -> item.stage.equals(stage)).findFirst().orElse(null);
    }

    public static boolean isBefore(String stage) {
        return of(stage) == BEFORE;
    }

    @Override
    public String[] array() {
        return ARRAYS;
    }

}
