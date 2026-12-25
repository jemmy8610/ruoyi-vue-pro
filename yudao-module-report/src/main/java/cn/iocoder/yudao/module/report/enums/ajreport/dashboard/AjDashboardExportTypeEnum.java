package cn.iocoder.yudao.module.report.enums.ajreport.dashboard;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * AJ 大屏 ZIP 的匯出方式，取值是匯出介面的 showDataSet 引數
 *
 * 0、1 同 AJ-Report 的 showDataSet；2 是本專案加的完整包，額外帶 dataset.json，需要資料集查詢許可權。
 * 其他取值不支援，不按完整包處理
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum AjDashboardExportTypeEnum implements ArrayValuable<Integer> {

    /**
     * 不包含資料集：元件的 dataType 置為 staticData，同 AJ-Report showDataSet=0，適合跨系統
     */
    STATIC(0, "不包含資料集"),
    /**
     * 包含資料集：保留元件的動態資料集引用和配置，不帶資料集定義，同 AJ-Report showDataSet=1（預設），適合目前系統
     */
    DYNAMIC(1, "包含資料集"),
    /**
     * 完整包：在「包含資料集」的基礎上，附帶元件引用的資料集定義 dataset.json（不含資料來源的連線配置）
     */
    WITH_DATA_SET(2, "完整包");

    /**
     * 全部型別值
     */
    public static final Integer[] ARRAYS = Arrays.stream(values()).map(AjDashboardExportTypeEnum::getType).toArray(Integer[]::new);

    /**
     * 型別
     */
    private final Integer type;
    /**
     * 名稱
     */
    private final String name;

    @Override
    public Integer[] array() {
        return ARRAYS;
    }

    public static AjDashboardExportTypeEnum of(Integer type) {
        return Arrays.stream(values()).filter(item -> item.type.equals(type)).findFirst().orElse(null);
    }

}
