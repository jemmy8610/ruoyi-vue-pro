package cn.iocoder.yudao.module.report.enums.ajreport.dashboard;

import cn.iocoder.yudao.framework.common.core.ArrayValuable;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * AJ 大屏的適配方式：檢視器（後台預覽、匿名分享）按它把設計尺寸的大屏鋪到瀏覽器視口
 *
 * 取值同前端 AJ_DASHBOARD_FIT_MODE；庫裡 fit_mode 列預設 {@link #CONTAIN}，新建大屏不傳時由列預設值寫入。
 * 檢視頁的查詢引數 ajDashboardFit 只覆蓋本次檢視，由前端處理，不經過這裡，也不儲存
 *
 * @author HUIHUI
 */
@Getter
@AllArgsConstructor
public enum AjDashboardFitModeEnum implements ArrayValuable<Integer> {

    /**
     * 等比居中：按寬高中較小的比例縮放，完整顯示，留邊居中
     */
    CONTAIN(1, "等比居中"),
    /**
     * 定寬滾動：寬度鋪滿視口，高度等比，超出時縱向滾動
     */
    WIDTH(2, "定寬滾動"),
    /**
     * 定高滾動：高度鋪滿視口，寬度等比，超出時橫向滾動
     */
    HEIGHT(3, "定高滾動"),
    /**
     * 拉伸鋪滿：寬高分別縮放到視口，不保持比例
     */
    FILL(4, "拉伸鋪滿"),
    /**
     * 寬度自適應：不縮放，元件左邊距、寬度按視口寬度同比伸縮，上邊距、高度和字號保持設計值，超出時縱向滾動
     */
    FLUID(5, "寬度自適應");

    /**
     * 全部適配模式值
     */
    public static final Integer[] ARRAYS = Arrays.stream(values()).map(AjDashboardFitModeEnum::getMode).toArray(Integer[]::new);

    /**
     * 適配方式
     */
    private final Integer mode;
    /**
     * 名稱
     */
    private final String name;

    @Override
    public Integer[] array() {
        return ARRAYS;
    }

}
