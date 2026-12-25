package cn.iocoder.yudao.framework.quartz.core.util;

import cn.hutool.core.date.LocalDateTimeUtil;
import org.quartz.CronExpression;

import java.text.ParseException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Quartz Cron 表示式的工具類
 *
 * @author 芋道原始碼
 */
public class CronUtils {

    /**
     * 驗證 CRON 表示式是否有效
     *
     * @param cronExpression CRON 表示式
     * @return 是否有效
     */
    public static boolean isValid(String cronExpression) {
        return CronExpression.isValidExpression(cronExpression);
    }

    /**
     * 基於 CRON 表示式，獲得下 n 個滿足執行的時間
     *
     * @param cronExpression CRON 表示式
     * @param n 數量
     * @return 滿足條件的執行時間
     */
    public static List<LocalDateTime> getNextTimes(String cronExpression, int n) {
        // 1. 獲得 CronExpression 物件
        CronExpression cron;
        try {
            cron = new CronExpression(cronExpression);
        } catch (ParseException e) {
            throw new IllegalArgumentException(e.getMessage());
        }
        // 2. 從目前開始計算，n 個滿足條件的
        Date now = new Date();
        List<LocalDateTime> nextTimes = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            Date nextTime = cron.getNextValidTimeAfter(now);
            // 2.1 如果 nextTime 為 null，說明沒有更多的有效時間，退出迴圈
            if (nextTime == null) {
                break;
            }
            nextTimes.add(LocalDateTimeUtil.of(nextTime));
            // 2.2 切換現在，為下一個觸發時間；
            now = nextTime;
        }
        return nextTimes;
    }

}
