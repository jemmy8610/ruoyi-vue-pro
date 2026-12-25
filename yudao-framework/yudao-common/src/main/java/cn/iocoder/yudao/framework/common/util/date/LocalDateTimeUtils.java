package cn.iocoder.yudao.framework.common.util.date;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.lang.Assert;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.enums.DateIntervalEnum;
import cn.iocoder.yudao.framework.common.util.collection.ArrayUtils;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.TimeZone;
import java.util.stream.Collectors;

import static cn.hutool.core.date.DatePattern.*;

/**
 * 時間工具類，用於 {@link LocalDate}、{@link LocalDateTime}
 *
 * @author 芋道原始碼
 */
public class LocalDateTimeUtils {

    /**
     * 按經過的時長計算天數，以 24 小時為一天，按指定精度四捨五入
     *
     * @param beginTime 開始時間
     * @param endTime 結束時間
     * @param scale 保留的小數位數
     * @return 按毫秒精度計算的天數，時間缺失時返回 null
     */
    public static BigDecimal getDaysBetween(LocalDateTime beginTime, LocalDateTime endTime, int scale) {
        if (beginTime == null || endTime == null) {
            return null;
        }
        return BigDecimal.valueOf(Duration.between(beginTime, endTime).toMillis())
                .divide(BigDecimal.valueOf(Duration.ofDays(1).toMillis()), scale, RoundingMode.HALF_UP);
    }

    /**
     * 按經過的時長計算天數，以 24 小時為一天，結果向上取整
     *
     * 與 {@link #getDaysBetweenInclusive(LocalDateTime, LocalDateTime)} 不同，本方法不按自然日期計數。
     * 例如跨午夜的 2 小時為 1 天，恰好 24 小時為 1 天，相同時刻為 0 天。
     *
     * @param beginTime 開始時間
     * @param endTime 結束時間
     * @return 按毫秒精度計算的天數，時間缺失時返回 null；反向區間按相同規則向上取整
     */
    public static Integer getDaysBetweenCeiling(LocalDateTime beginTime, LocalDateTime endTime) {
        if (beginTime == null || endTime == null) {
            return null;
        }
        return BigDecimal.valueOf(Duration.between(beginTime, endTime).toMillis())
                .divide(BigDecimal.valueOf(Duration.ofDays(1).toMillis()), 0, RoundingMode.CEILING).intValueExact();
    }

    /**
     * 計算包含首尾日期的自然日數，不足一天按對應自然日期計算
     *
     * @param beginTime 開始時間
     * @param endTime 結束時間
     * @return 自然日數，時間缺失時返回 null；結束日期早於開始日期時返回非正數
     */
    public static Integer getDaysBetweenInclusive(LocalDateTime beginTime, LocalDateTime endTime) {
        if (beginTime == null || endTime == null) {
            return null;
        }
        return Math.toIntExact(ChronoUnit.DAYS.between(beginTime.toLocalDate(), endTime.toLocalDate()) + 1);
    }

    /**
     * 空的 LocalDateTime 物件，主要用於 DB 唯一索引的預設值
     */
    public static LocalDateTime EMPTY = buildTime(1970, 1, 1);

    public static DateTimeFormatter UTC_MS_WITH_XXX_OFFSET_FORMATTER = createFormatter(UTC_MS_WITH_XXX_OFFSET_PATTERN);

    /**
     * 預設時區
     */
    private static final ZoneId DEFAULT_ZONE_ID = TimeZone.getTimeZone(DateUtils.TIME_ZONE_DEFAULT).toZoneId();

    /**
     * 解析時間
     *
     * 相比 {@link LocalDateTimeUtil#parse(CharSequence)} 方法來說，會盡量去解析，直到成功
     *
     * @param time 時間
     * @return 時間字串
     */
    public static LocalDateTime parse(String time) {
        try {
            return LocalDateTimeUtil.parse(time, DatePattern.NORM_DATE_PATTERN);
        } catch (DateTimeParseException e) {
            return LocalDateTimeUtil.parse(time);
        }
    }

    /**
     * 解析年月字串為 {@link YearMonth}，格式為 yyyy-MM
     *
     * @param month 年月字串
     * @return 年月
     */
    public static YearMonth parseYearMonth(String month) {
        return YearMonth.parse(month, NORM_MONTH_FORMATTER);
    }

    public static LocalDateTime addTime(Duration duration) {
        return LocalDateTime.now().plus(duration);
    }

    public static LocalDateTime minusTime(Duration duration) {
        return LocalDateTime.now().minus(duration);
    }

    public static boolean beforeNow(LocalDateTime date) {
        return date.isBefore(LocalDateTime.now());
    }

    public static boolean afterNow(LocalDateTime date) {
        return date.isAfter(LocalDateTime.now());
    }

    public static boolean beforeOrEqualNow(LocalDateTime time) {
        LocalDateTime now = LocalDateTime.now();
        return time.isBefore(now) || time.isEqual(now);
    }

    public static boolean beforeNow(LocalDate date) {
        return date.isBefore(LocalDate.now());
    }

    public static boolean beforeOrEqualNow(LocalDate date) {
        LocalDate today = LocalDate.now();
        return date.isBefore(today) || date.isEqual(today);
    }

    public static boolean afterNow(LocalDate date) {
        return date.isAfter(LocalDate.now());
    }

    /**
     * 判斷時間是否處於一月
     *
     * @param time 時間
     * @return 是否處於一月
     */
    public static boolean isJanuary(LocalDateTime time) {
        return time.getMonthValue() == 1;
    }

    /**
     * 判斷第一個日期是否早於或等於第二個日期
     *
     * @param firstDate 第一個日期
     * @param secondDate 第二個日期
     * @return 是否早於或等於
     */
    public static boolean isBeforeOrEqual(LocalDate firstDate, LocalDate secondDate) {
        return firstDate.isBefore(secondDate) || firstDate.isEqual(secondDate);
    }

    /**
     * 判斷第一個日期是否晚於或等於第二個日期
     *
     * @param firstDate 第一個日期
     * @param secondDate 第二個日期
     * @return 是否晚於或等於
     */
    public static boolean isAfterOrEqual(LocalDate firstDate, LocalDate secondDate) {
        return firstDate.isAfter(secondDate) || firstDate.isEqual(secondDate);
    }

    /**
     * 判斷第一個時間是否早於或等於第二個時間
     *
     * @param firstTime 第一個時間
     * @param secondTime 第二個時間
     * @return 是否早於或等於
     */
    public static boolean isBeforeOrEqual(LocalDateTime firstTime, LocalDateTime secondTime) {
        return firstTime.isBefore(secondTime) || firstTime.isEqual(secondTime);
    }

    /**
     * 判斷第一個時間是否晚於或等於第二個時間
     *
     * @param firstTime 第一個時間
     * @param secondTime 第二個時間
     * @return 是否晚於或等於
     */
    public static boolean isAfterOrEqual(LocalDateTime firstTime, LocalDateTime secondTime) {
        return firstTime.isAfter(secondTime) || firstTime.isEqual(secondTime);
    }

    /**
     * 判斷時間範圍是否有效
     *
     * @param beginTime 開始時間
     * @param endTime 結束時間
     * @return 開始、結束時間非空，且結束時間晚於開始時間時返回 {@code true}
     */
    public static boolean isTimeRangeValid(LocalDateTime beginTime, LocalDateTime endTime) {
        return beginTime != null && endTime != null && endTime.isAfter(beginTime);
    }

    /**
     * 判斷時間範圍是否存在有效邊界
     *
     * @param times 時間範圍
     * @return 任一邊界非空時返回 {@code true}
     */
    public static boolean isTimeRangePresent(LocalDateTime[] times) {
        return ArrayUtils.get(times, 0) != null || ArrayUtils.get(times, 1) != null;
    }

    /**
     * 判斷指定日期是否位於閉區間內
     *
     * @param beginDate 開始日期
     * @param endDate 結束日期
     * @param date 指定日期
     * @return 是否位於閉區間內
     */
    public static boolean isBetween(LocalDate beginDate, LocalDate endDate, LocalDate date) {
        return beginDate != null && endDate != null && date != null
                && isAfterOrEqual(date, beginDate) && isBeforeOrEqual(date, endDate);
    }

    /**
     * 判斷指定日期是否不在閉區間內
     *
     * @param beginDate 開始日期
     * @param endDate 結束日期
     * @param date 指定日期
     * @return 是否不在閉區間內；任一引數為空時返回 {@code true}
     */
    public static boolean isNotBetween(LocalDate beginDate, LocalDate endDate, LocalDate date) {
        return !isBetween(beginDate, endDate, date);
    }

    /**
     * 判斷指定時間是否位於閉區間內
     *
     * @param beginTime 開始時間
     * @param endTime 結束時間
     * @param time 指定時間
     * @return 是否位於閉區間內
     */
    public static boolean isBetween(LocalDateTime beginTime, LocalDateTime endTime, LocalDateTime time) {
        return beginTime != null && endTime != null && time != null
                && isAfterOrEqual(time, beginTime) && isBeforeOrEqual(time, endTime);
    }

    /**
     * 判斷指定時間是否不在閉區間內
     *
     * @param beginTime 開始時間
     * @param endTime 結束時間
     * @param time 指定時間
     * @return 是否不在閉區間內；任一引數為空時返回 {@code true}
     */
    public static boolean isNotBetween(LocalDateTime beginTime, LocalDateTime endTime, LocalDateTime time) {
        return !isBetween(beginTime, endTime, time);
    }

    /**
     * 計算兩個日期之間經過的完整年數
     *
     * @param beginDate 開始日期
     * @param endDate 結束日期
     * @return 完整年數；日期為空或開始日期晚於結束日期時，返回 0
     */
    public static int getYearsBetween(LocalDate beginDate, LocalDate endDate) {
        if (beginDate == null || endDate == null || beginDate.isAfter(endDate)) {
            return 0;
        }
        return Period.between(beginDate, endDate).getYears();
    }

    /**
     * 計算從起點開始經過指定工作日後的時間，保留起點的時分秒
     *
     * 起點當天不計入；例如週五 10:00 加 1 個工作日為下週一 10:00，週六加 1 個工作日同樣為下週一。
     * 工作日只排除週六、週日，不排除法定節假日與調休
     *
     * @param start 起點
     * @param workdays 工作日數，不能為負數
     * @return 截止時間；起點為空時返回 null
     */
    public static LocalDateTime plusWorkdays(LocalDateTime start, int workdays) {
        if (start == null) {
            return null;
        }
        if (workdays < 0) {
            throw new IllegalArgumentException("工作日數不能為負數");
        }
        LocalDateTime result = start;
        int remaining = workdays;
        while (remaining > 0) {
            result = result.plusDays(1);
            if (!LocalDateTimeUtil.isWeekend(result)) {
                remaining--;
            }
        }
        return result;
    }

    /**
     * 統計兩個時間之間經過的工作日數，按日期計算，起點當天不計入
     *
     * 工作日只排除週六、週日，不排除法定節假日與調休
     *
     * @param start 起點
     * @param end 終點
     * @return 工作日數；任一時間為空或終點不晚於起點時返回 0
     */
    public static int countWorkdays(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null || !end.isAfter(start)) {
            return 0;
        }
        int count = 0;
        LocalDate endDate = end.toLocalDate();
        for (LocalDate date = start.toLocalDate().plusDays(1); !date.isAfter(endDate); date = date.plusDays(1)) {
            if (!LocalDateTimeUtil.isWeekend(date)) {
                count++;
            }
        }
        return count;
    }

    /**
     * 從時間範圍列表中扣除指定時間範圍
     *
     * @param sourceRanges 原時間範圍列表
     * @param excludedRange 需要扣除的時間範圍
     * @return 扣除後的時間範圍列表
     */
    public static List<TimeRange> subtractTimeRanges(List<TimeRange> sourceRanges, TimeRange excludedRange) {
        List<TimeRange> result = new ArrayList<>();
        for (TimeRange sourceRange : sourceRanges) {
            TimeRange overlap = intersectTimeRange(sourceRange, excludedRange);
            if (overlap == null) {
                result.add(sourceRange);
                continue;
            }
            if (sourceRange.getStartTime().isBefore(overlap.getStartTime())) {
                result.add(new TimeRange(sourceRange.getStartTime(), overlap.getStartTime()));
            }
            if (overlap.getEndTime().isBefore(sourceRange.getEndTime())) {
                result.add(new TimeRange(overlap.getEndTime(), sourceRange.getEndTime()));
            }
        }
        return result;
    }

    /**
     * 合併重疊或首尾相接的時間範圍
     *
     * @param timeRanges 時間範圍列表
     * @return 合併後的時間範圍列表
     */
    public static List<TimeRange> mergeTimeRanges(List<TimeRange> timeRanges) {
        if (CollUtil.isEmpty(timeRanges)) {
            return Collections.emptyList();
        }
        List<TimeRange> sortedRanges = timeRanges.stream()
                .sorted(Comparator.comparing(TimeRange::getStartTime))
                .collect(Collectors.toList());
        List<TimeRange> result = new ArrayList<>();
        TimeRange currentRange = CollUtil.getFirst(sortedRanges);
        for (int i = 1; i < sortedRanges.size(); i++) {
            TimeRange nextRange = sortedRanges.get(i);
            // 下一段的開始晚於目前段的結束，兩段之間有空隙，不合並；開始等於結束視為首尾相接，會合並
            if (nextRange.getStartTime().isAfter(currentRange.getEndTime())) {
                result.add(currentRange);
                currentRange = nextRange;
                continue;
            }
            LocalDateTime endTime = currentRange.getEndTime().isAfter(nextRange.getEndTime())
                    ? currentRange.getEndTime() : nextRange.getEndTime();
            currentRange = new TimeRange(currentRange.getStartTime(), endTime);
        }
        result.add(currentRange);
        return result;
    }

    /**
     * 計算兩個時間範圍列表的交集
     *
     * @param firstRanges 第一組時間範圍
     * @param secondRanges 第二組時間範圍
     * @return 合併後的交集時間範圍列表
     */
    public static List<TimeRange> intersectTimeRanges(
            List<TimeRange> firstRanges, List<TimeRange> secondRanges) {
        List<TimeRange> result = new ArrayList<>();
        for (TimeRange firstRange : firstRanges) {
            for (TimeRange secondRange : secondRanges) {
                TimeRange overlap = intersectTimeRange(firstRange, secondRange);
                if (overlap != null) {
                    result.add(overlap);
                }
            }
        }
        return mergeTimeRanges(result);
    }

    /**
     * 計算兩個時間範圍的交集
     *
     * @param firstRange 第一個時間範圍
     * @param secondRange 第二個時間範圍
     * @return 交集時間範圍；沒有交集時返回 {@code null}
     */
    public static TimeRange intersectTimeRange(TimeRange firstRange, TimeRange secondRange) {
        LocalDateTime startTime = firstRange.getStartTime().isAfter(secondRange.getStartTime())
                ? firstRange.getStartTime() : secondRange.getStartTime();
        LocalDateTime endTime = firstRange.getEndTime().isBefore(secondRange.getEndTime())
                ? firstRange.getEndTime() : secondRange.getEndTime();
        return endTime.isAfter(startTime) ? new TimeRange(startTime, endTime) : null;
    }

    /**
     * 計算時間範圍的總分鐘數
     *
     * @param timeRanges 時間範圍列表
     * @return 總分鐘數
     */
    public static int calculateDurationMinutes(List<TimeRange> timeRanges) {
        return timeRanges.stream()
                .mapToInt(range -> Math.toIntExact(Duration.between(
                        range.getStartTime(), range.getEndTime()).toMinutes()))
                .sum();
    }

    /**
     * 構建日期範圍內每天對應的時間範圍
     *
     * 當結束時刻早於或等於開始時刻時，按跨天時間範圍處理。
     *
     * @param beginDate 開始日期
     * @param endDate 結束日期
     * @param beginTime 每日開始時刻
     * @param endTime 每日結束時刻
     * @return 每日時間範圍列表
     */
    public static List<TimeRange> buildDailyTimeRanges(
            LocalDate beginDate, LocalDate endDate, LocalTime beginTime, LocalTime endTime) {
        if (beginDate == null || endDate == null || beginTime == null || endTime == null
                || beginDate.isAfter(endDate)) {
            return Collections.emptyList();
        }
        List<TimeRange> result = new ArrayList<>();
        for (LocalDate date = beginDate; isBeforeOrEqual(date, endDate); date = date.plusDays(1)) {
            LocalDateTime rangeBeginTime = date.atTime(beginTime);
            LocalDateTime rangeEndTime = date.atTime(endTime);
            if (rangeEndTime.isBefore(rangeBeginTime) || rangeEndTime.isEqual(rangeBeginTime)) {
                rangeEndTime = rangeEndTime.plusDays(1);
            }
            result.add(new TimeRange(rangeBeginTime, rangeEndTime));
        }
        return result;
    }

    /**
     * 查詢包含指定時刻的每日時間範圍
     *
     * 每日時間範圍允許跨天，因此會同時檢查基準日期的前一天、當天和後一天。
     * 範圍匹配使用左右閉區間。
     *
     * @param date 基準日期
     * @param beginTime 每日開始時刻
     * @param endTime 每日結束時刻
     * @param time 指定時刻
     * @return 包含指定時刻的時間範圍；不存在時返回 {@code null}
     */
    public static TimeRange findDailyTimeRange(
            LocalDate date, LocalTime beginTime, LocalTime endTime, LocalDateTime time) {
        if (date == null || time == null) {
            return null;
        }
        List<TimeRange> timeRanges = buildDailyTimeRanges(
                date.minusDays(1), date.plusDays(1), beginTime, endTime);
        return CollUtil.findOne(timeRanges, timeRange -> isBetween(
                timeRange.getStartTime(), timeRange.getEndTime(), time));
    }

    /**
     * 將 Unix 秒時間戳轉換為預設時區的本地時間
     *
     * @param epochSecond Unix 秒時間戳
     * @return 本地時間
     */
    public static LocalDateTime ofEpochSecond(long epochSecond) {
        return ofEpochSecond(epochSecond, DEFAULT_ZONE_ID);
    }

    /**
     * 將 Unix 秒時間戳轉換為指定時區的本地時間
     *
     * @param epochSecond Unix 秒時間戳
     * @param zoneId 時區編號
     * @return 本地時間
     */
    public static LocalDateTime ofEpochSecond(long epochSecond, ZoneId zoneId) {
        return LocalDateTime.ofInstant(Instant.ofEpochSecond(epochSecond), zoneId);
    }

    /**
     * 建立指定時間
     *
     * @param year  年
     * @param month 月
     * @param day   日
     * @return 指定時間
     */
    public static LocalDateTime buildTime(int year, int month, int day) {
        return LocalDateTime.of(year, month, day, 0, 0, 0);
    }

    public static LocalDateTime[] buildBetweenTime(int year1, int month1, int day1,
                                                   int year2, int month2, int day2) {
        return new LocalDateTime[]{buildTime(year1, month1, day1), buildTime(year2, month2, day2)};
    }

    /**
     * 判指定斷時間，是否在該時間範圍內
     *
     * @param startTime 開始時間
     * @param endTime 結束時間
     * @param time 指定時間
     * @return 是否
     */
    public static boolean isBetween(LocalDateTime startTime, LocalDateTime endTime, Timestamp time) {
        if (startTime == null || endTime == null || time == null) {
            return false;
        }
        return LocalDateTimeUtil.isIn(LocalDateTimeUtil.of(time), startTime, endTime);
    }

    /**
     * 判指定斷時間，是否在該時間範圍內
     *
     * @param startTime 開始時間
     * @param endTime 結束時間
     * @param time 指定時間
     * @return 是否
     */
    public static boolean isBetween(LocalDateTime startTime, LocalDateTime endTime, String time) {
        if (startTime == null || endTime == null || time == null) {
            return false;
        }
        return LocalDateTimeUtil.isIn(parse(time), startTime, endTime);
    }

    /**
     * 判斷目前時間是否在該時間範圍內
     *
     * @param startTime 開始時間
     * @param endTime   結束時間
     * @return 是否
     */
    public static boolean isBetween(LocalDateTime startTime, LocalDateTime endTime) {
        if (startTime == null || endTime == null) {
            return false;
        }
        return LocalDateTimeUtil.isIn(LocalDateTime.now(), startTime, endTime);
    }

    /**
     * 判斷目前時間是否在該時間範圍內
     *
     * @param startTime 開始時間
     * @param endTime   結束時間
     * @return 是否
     */
    public static boolean isBetween(String startTime, String endTime) {
        if (startTime == null || endTime == null) {
            return false;
        }
        LocalDate nowDate = LocalDate.now();
        return LocalDateTimeUtil.isIn(LocalDateTime.now(),
                LocalDateTime.of(nowDate, LocalTime.parse(startTime)),
                LocalDateTime.of(nowDate, LocalTime.parse(endTime)));
    }

    /**
     * 判斷時間段是否重疊
     *
     * @param startTime1 開始 time1
     * @param endTime1   結束 time1
     * @param startTime2 開始 time2
     * @param endTime2   結束 time2
     * @return 重疊：true 不重疊：false
     */
    public static boolean isOverlap(LocalTime startTime1, LocalTime endTime1, LocalTime startTime2, LocalTime endTime2) {
        LocalDate nowDate = LocalDate.now();
        return LocalDateTimeUtil.isOverlap(LocalDateTime.of(nowDate, startTime1), LocalDateTime.of(nowDate, endTime1),
                LocalDateTime.of(nowDate, startTime2), LocalDateTime.of(nowDate, endTime2));
    }

    /**
     * 獲得指定日期的開始時間
     *
     * @param date 日期
     * @return 當日開始時間；日期為空時返回 {@code null}
     */
    public static LocalDateTime getDayBeginTime(LocalDate date) {
        return date == null ? null : date.atStartOfDay();
    }

    /**
     * 獲得指定時間所在日期的開始時間
     *
     * @param time 時間
     * @return 當日開始時間；時間為空時返回 {@code null}
     */
    public static LocalDateTime getDayBeginTime(LocalDateTime time) {
        return time == null ? null : getDayBeginTime(time.toLocalDate());
    }

    /**
     * 獲得指定日期的結束時間
     *
     * @param date 日期
     * @return 當日結束時間；日期為空時返回 {@code null}
     */
    public static LocalDateTime getDayEndTime(LocalDate date) {
        return date == null ? null : date.atTime(LocalTime.MAX);
    }

    /**
     * 獲得指定時間所在日期的結束時間
     *
     * @param time 時間
     * @return 當日結束時間；時間為空時返回 {@code null}
     */
    public static LocalDateTime getDayEndTime(LocalDateTime time) {
        return time == null ? null : getDayEndTime(time.toLocalDate());
    }

    /**
     * 獲得自然日期範圍對應的日期時間閉區間
     *
     * @param beginDate 開始日期
     * @param endDate 結束日期
     * @return 從開始日期零點到結束日期最後時刻的閉區間；兩個日期都為空時返回 {@code null}
     */
    public static LocalDateTime[] getDateTimeRange(LocalDate beginDate, LocalDate endDate) {
        if (beginDate == null && endDate == null) {
            return null;
        }
        return new LocalDateTime[]{getDayBeginTime(beginDate), getDayEndTime(endDate)};
    }

    /**
     * 獲得指定月份的日期時間閉區間
     *
     * @param year 年份
     * @param month 月份
     * @return 從當月月初零點到月末最後時刻的閉區間
     */
    public static LocalDateTime[] getMonthDateTimeRange(int year, int month) {
        LocalDate monthBeginDate = LocalDate.of(year, month, 1);
        return getDateTimeRange(monthBeginDate, monthBeginDate.with(TemporalAdjusters.lastDayOfMonth()));
    }

    /**
     * 取得指定日期所在的月份的開始時間
     * 例如：2023-09-30 00:00:00,000
     *
     * @param date 日期
     * @return 月份的開始時間
     */
    public static LocalDateTime beginOfMonth(LocalDateTime date) {
        return date.with(TemporalAdjusters.firstDayOfMonth()).with(LocalTime.MIN);
    }

    /**
     * 取得指定日期的開始時間
     *
     * @param date 日期
     * @return 當日開始時間
     */
    public static LocalDateTime beginOfDay(LocalDateTime date) {
        return date.with(LocalTime.MIN);
    }

    /**
     * 取得指定日期所在的月份的最後時間
     * 例如：2023-09-30 23:59:59,999
     *
     * @param date 日期
     * @return 月份的結束時間
     */
    public static LocalDateTime endOfMonth(LocalDateTime date) {
        return date.with(TemporalAdjusters.lastDayOfMonth()).with(LocalTime.MAX);
    }

    /**
     * 獲得指定年月的月初時間
     *
     * @param year 年份
     * @param month 月份
     * @return 月初時間
     */
    public static LocalDateTime getMonthBeginTime(int year, int month) {
        return LocalDateTime.of(year, month, 1, 0, 0);
    }

    /**
     * 獲得指定年月的月初時間
     *
     * @param month 年月
     * @return 月初時間
     */
    public static LocalDateTime getMonthBeginTime(YearMonth month) {
        return getMonthBeginTime(month.getYear(), month.getMonthValue());
    }

    /**
     * 獲得指定年月的下月月初時間
     *
     * @param year 年份
     * @param month 月份
     * @return 下月月初時間
     */
    public static LocalDateTime getNextMonthBeginTime(int year, int month) {
        return getMonthBeginTime(year, month).plusMonths(1);
    }

    /**
     * 獲得指定年月的下月月初時間
     *
     * @param month 年月
     * @return 下月月初時間
     */
    public static LocalDateTime getNextMonthBeginTime(YearMonth month) {
        return getMonthBeginTime(month).plusMonths(1);
    }

    /**
     * 判斷兩個時間段是否存在正時長的重疊
     *
     * @param beginTime1 第一個範圍的開始時間
     * @param endTime1 第一個範圍的結束時間
     * @param beginTime2 第二個範圍的開始時間
     * @param endTime2 第二個範圍的結束時間
     * @return 是否存在正時長的重疊
     */
    public static boolean isOverlap(LocalDateTime beginTime1, LocalDateTime endTime1,
                                    LocalDateTime beginTime2, LocalDateTime endTime2) {
        if (beginTime1 == null || endTime1 == null || beginTime2 == null || endTime2 == null) {
            return false;
        }
        return beginTime1.isBefore(endTime2) && endTime1.isAfter(beginTime2);
    }

    /**
     * 判斷兩個左右閉合的時間範圍是否重疊
     *
     * @param beginTime1 第一個範圍的開始時間
     * @param endTime1 第一個範圍的結束時間
     * @param beginTime2 第二個範圍的開始時間
     * @param endTime2 第二個範圍的結束時間
     * @return 是否重疊
     */
    public static boolean isClosedRangeOverlap(LocalDateTime beginTime1, LocalDateTime endTime1,
                                               LocalDateTime beginTime2, LocalDateTime endTime2) {
        if (beginTime1 == null || endTime1 == null || beginTime2 == null || endTime2 == null) {
            return false;
        }
        return isBeforeOrEqual(beginTime1, endTime2) && isAfterOrEqual(endTime1, beginTime2);
    }

    /**
     * 獲得指定日期所在季度
     *
     * @param date 日期
     * @return 所在季度
     */
    public static int getQuarterOfYear(LocalDateTime date) {
        return (date.getMonthValue() - 1) / 3 + 1;
    }

    /**
     * 取得指定日期到現在過了幾天，如果指定日期在目前日期之後，取得結果為負
     *
     * @param dateTime 日期
     * @return 相差天數
     */
    public static Long between(LocalDateTime dateTime) {
        return LocalDateTimeUtil.between(dateTime, LocalDateTime.now(), ChronoUnit.DAYS);
    }

    /**
     * 取得今天的開始時間
     *
     * @return 今天
     */
    public static LocalDateTime getToday() {
        return LocalDateTimeUtil.beginOfDay(LocalDateTime.now());
    }

    /**
     * 取得昨天的開始時間
     *
     * @return 昨天
     */
    public static LocalDateTime getYesterday() {
        return LocalDateTimeUtil.beginOfDay(LocalDateTime.now().minusDays(1));
    }

    /**
     * 取得本月的開始時間
     *
     * @return 本月
     */
    public static LocalDateTime getMonth() {
        return beginOfMonth(LocalDateTime.now());
    }

    /**
     * 取得本年的開始時間
     *
     * @return 本年
     */
    public static LocalDateTime getYear() {
        return LocalDateTime.now().with(TemporalAdjusters.firstDayOfYear()).with(LocalTime.MIN);
    }

    /**
     * 取得最近 N 天的 0 點時刻序列（升序，含今天）
     * <p>
     * 例：getLatestDays(3) 返回 [前天 00:00, 昨天 00:00, 今天 00:00]
     *
     * @param days 天數（含今天）
     * @return 升序的 LocalDateTime 列表
     */
    public static List<LocalDateTime> getLatestDays(int days) {
        LocalDateTime today = getToday();
        List<LocalDateTime> dates = new ArrayList<>(days);
        for (int i = days - 1; i >= 0; i--) {
            dates.add(today.minusDays(i));
        }
        return dates;
    }

    public static List<LocalDateTime[]> getDateRangeList(LocalDateTime startTime,
                                                         LocalDateTime endTime,
                                                         Integer interval) {
        // 1.1 找到列舉
        DateIntervalEnum intervalEnum = DateIntervalEnum.valueOf(interval);
        Assert.notNull(intervalEnum, "interval({}} 找不到對應的列舉", interval);
        // 1.2 將時間對齊
        startTime = LocalDateTimeUtil.beginOfDay(startTime);
        endTime = LocalDateTimeUtil.endOfDay(endTime);

        // 2. 迴圈，生成時間範圍
        List<LocalDateTime[]> timeRanges = new ArrayList<>();
        switch (intervalEnum) {
            case HOUR:
                while (startTime.isBefore(endTime)) {
                    timeRanges.add(new LocalDateTime[]{startTime, startTime.plusHours(1).minusNanos(1)});
                    startTime = startTime.plusHours(1);
                }
            case DAY:
                while (startTime.isBefore(endTime)) {
                    timeRanges.add(new LocalDateTime[]{startTime, startTime.plusDays(1).minusNanos(1)});
                    startTime = startTime.plusDays(1);
                }
                break;
            case WEEK:
                while (startTime.isBefore(endTime)) {
                    LocalDateTime endOfWeek = startTime.with(DayOfWeek.SUNDAY).plusDays(1).minusNanos(1);
                    timeRanges.add(new LocalDateTime[]{startTime, endOfWeek});
                    startTime = endOfWeek.plusNanos(1);
                }
                break;
            case MONTH:
                while (startTime.isBefore(endTime)) {
                    LocalDateTime endOfMonth = startTime.with(TemporalAdjusters.lastDayOfMonth()).plusDays(1).minusNanos(1);
                    timeRanges.add(new LocalDateTime[]{startTime, endOfMonth});
                    startTime = endOfMonth.plusNanos(1);
                }
                break;
            case QUARTER:
                while (startTime.isBefore(endTime)) {
                    int quarterOfYear = getQuarterOfYear(startTime);
                    LocalDateTime quarterEnd = quarterOfYear == 4
                            ? startTime.with(TemporalAdjusters.lastDayOfYear()).plusDays(1).minusNanos(1)
                            : startTime.withMonth(quarterOfYear * 3 + 1).withDayOfMonth(1).minusNanos(1);
                    timeRanges.add(new LocalDateTime[]{startTime, quarterEnd});
                    startTime = quarterEnd.plusNanos(1);
                }
                break;
            case YEAR:
                while (startTime.isBefore(endTime)) {
                    LocalDateTime endOfYear = startTime.with(TemporalAdjusters.lastDayOfYear()).plusDays(1).minusNanos(1);
                    timeRanges.add(new LocalDateTime[]{startTime, endOfYear});
                    startTime = endOfYear.plusNanos(1);
                }
                break;
            default:
                throw new IllegalArgumentException("Invalid interval: " + interval);
        }
        // 3. 兜底，最後一個時間，需要保持在 endTime 之前
        LocalDateTime[] lastTimeRange = CollUtil.getLast(timeRanges);
        if (lastTimeRange != null) {
            lastTimeRange[1] = endTime;
        }
        return timeRanges;
    }

    /**
     * 取得從開始日期起的日期列表
     *
     * @param startDate 開始日期
     * @param days 天數
     * @return 日期列表，包含開始日期
     */
    public static List<LocalDate> getDateList(LocalDate startDate, int days) {
        List<LocalDate> dateList = new ArrayList<>(days);
        for (int i = 0; i < days; i++) {
            dateList.add(startDate.plusDays(i));
        }
        return dateList;
    }

    /**
     * 格式化時間範圍
     *
     * @param startTime 開始時間
     * @param endTime   結束時間
     * @param interval  時間間隔
     * @return 時間範圍
     */
    public static String formatDateRange(LocalDateTime startTime, LocalDateTime endTime, Integer interval) {
        // 1. 找到列舉
        DateIntervalEnum intervalEnum = DateIntervalEnum.valueOf(interval);
        Assert.notNull(intervalEnum, "interval({}} 找不到對應的列舉", interval);

        // 2. 迴圈，生成時間範圍
        switch (intervalEnum) {
            case HOUR:
                return LocalDateTimeUtil.format(startTime, DatePattern.NORM_DATETIME_MINUTE_PATTERN);
            case DAY:
                return LocalDateTimeUtil.format(startTime, DatePattern.NORM_DATE_PATTERN);
            case WEEK:
                return LocalDateTimeUtil.format(startTime, DatePattern.NORM_DATE_PATTERN)
                        + StrUtil.format("(第 {} 周)", LocalDateTimeUtil.weekOfYear(startTime));
            case MONTH:
                return LocalDateTimeUtil.format(startTime, DatePattern.NORM_MONTH_PATTERN);
            case QUARTER:
                return StrUtil.format("{}-Q{}", startTime.getYear(), getQuarterOfYear(startTime));
            case YEAR:
                return LocalDateTimeUtil.format(startTime, DatePattern.NORM_YEAR_PATTERN);
            default:
                throw new IllegalArgumentException("Invalid interval: " + interval);
        }
    }

    /**
     * 取得指定日期所在季度的第一天
     *
     * @param date 日期
     * @return 所在季度的第一天
     */
    public static LocalDate getQuarterStart(LocalDate date) {
        Month firstMonthOfQuarter = date.getMonth().firstMonthOfQuarter();
        return LocalDate.of(date.getYear(), firstMonthOfQuarter, 1);
    }

    /**
     * 取得指定日期所在周的第一天（週一）
     *
     * @param date 日期
     * @return 所在周的週一
     */
    public static LocalDate getWeekStart(LocalDate date) {
        return date.with(DayOfWeek.MONDAY);
    }

    /**
     * 將給定的 {@link LocalDateTime} 轉換為自 Unix 紀元時間（1970-01-01T00:00:00Z）以來的秒數。
     *
     * @param sourceDateTime 需要轉換的本地日期時間，不能為空
     * @return 自 1970-01-01T00:00:00Z 起的秒數（epoch second）
     * @throws NullPointerException 如果 {@code sourceDateTime} 為 {@code null}
     * @throws DateTimeException 如果轉換過程中發生時間超出範圍或其他時間處理異常
     */
    public static Long toEpochSecond(LocalDateTime sourceDateTime) {
        return toEpochSecond(sourceDateTime, DEFAULT_ZONE_ID);
    }

    /**
     * 將給定的 {@link LocalDateTime} 按指定時區轉換為自 Unix 紀元時間（1970-01-01T00:00:00Z）以來的秒數。
     *
     * @param sourceDateTime 需要轉換的本地日期時間，不能為空
     * @param zoneId 時區編號
     * @return 自 1970-01-01T00:00:00Z 起的秒數（epoch second）
     */
    public static Long toEpochSecond(LocalDateTime sourceDateTime, ZoneId zoneId) {
        return sourceDateTime.atZone(zoneId).toEpochSecond();
    }

    /**
     * 時間範圍
     */
    @Getter
    @AllArgsConstructor
    @SuppressWarnings("ClassCanBeRecord")
    public static class TimeRange {

        /**
         * 開始時間
         */
        private final LocalDateTime startTime;
        /**
         * 結束時間
         */
        private final LocalDateTime endTime;

    }

}
