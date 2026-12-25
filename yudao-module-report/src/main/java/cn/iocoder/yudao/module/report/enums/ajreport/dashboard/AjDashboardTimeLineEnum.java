package cn.iocoder.yudao.module.report.enums.ajreport.dashboard;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;

/**
 * AJ 大屏時間軸的顆粒度，取值與格式同 AJ-Report 的 setTimeLineFormat
 *
 * 顆粒度是前端圖表屬性（chartProperties）裡欄位的用途，隨大屏儲存，不能改
 *
 * @author 芋道原始碼
 */
@Getter
@AllArgsConstructor
public enum AjDashboardTimeLineEnum {

    // 分鐘：源沒有，按上游建議（I64MNA）補充；展示格式帶年月日，避免跨天、跨年時提前結束補全；
    // 資料行的時間常帶秒，按分鐘歸桶匹配（見 AjDashboardServiceImpl#groupRowsByMinute）
    MINUTE("xAxis-minute", "yyyy-MM-dd HH:mm", "yyyy-MM-dd HH:mm", ChronoUnit.MINUTES),
    HOUR("xAxis-hour", "yyyy-MM-dd HH", "MM-dd HH", ChronoUnit.HOURS),
    DAY("xAxis-day", "yyyy-MM-dd", "yyyy-MM-dd", ChronoUnit.DAYS),
    MONTH("xAxis-month", "yyyy-MM", "yyyy-MM", ChronoUnit.MONTHS),
    YEAR("xAxis-year", "yyyy", "yyyy", ChronoUnit.YEARS);

    /**
     * 顆粒度
     */
    private final String particle;
    /**
     * 資料裡時間欄位的格式：補全的時間點按它生成，並按它匹配資料行
     */
    private final String dataPattern;
    /**
     * 展示格式：補全到終點的判斷按它比較（同源，按小時時不帶年份）
     */
    private final String showPattern;
    /**
     * 補全的步長
     */
    private final ChronoUnit unit;

    public DateTimeFormatter getDataFormatter() {
        return DateTimeFormatter.ofPattern(dataPattern);
    }

    public DateTimeFormatter getShowFormatter() {
        return DateTimeFormatter.ofPattern(showPattern);
    }

    public static AjDashboardTimeLineEnum of(String particle) {
        return Arrays.stream(values()).filter(item -> item.particle.equals(particle)).findFirst().orElse(null);
    }

}
