package cn.iocoder.yudao.framework.common.util.date;

import cn.hutool.core.collection.CollUtil;
import cn.iocoder.yudao.framework.common.util.date.LocalDateTimeUtils.TimeRange;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link LocalDateTimeUtils} 的單元測試
 *
 * @author 芋道原始碼
 */
public class LocalDateTimeUtilsTest {

    @Test
    public void testGetDaysBetween() {
        // 準備引數
        LocalDateTime beginTime = LocalDateTime.of(2026, 12, 31, 23, 0);

        // 呼叫，並斷言：按時長四捨五入，跨日不改變計算規則
        assertEquals(new BigDecimal("0.0"), LocalDateTimeUtils.getDaysBetween(beginTime, beginTime, 1));
        assertEquals(new BigDecimal("0.5"), LocalDateTimeUtils.getDaysBetween(beginTime, beginTime.plusHours(12), 1));
        assertEquals(new BigDecimal("0.1"), LocalDateTimeUtils.getDaysBetween(beginTime, beginTime.plusMinutes(72), 1));
        assertEquals(new BigDecimal("0.0"), LocalDateTimeUtils.getDaysBetween(beginTime, beginTime.plusMinutes(71), 1));
        assertEquals(new BigDecimal("1.1"), LocalDateTimeUtils.getDaysBetween(beginTime, beginTime.plusHours(26), 1));
        assertEquals(new BigDecimal("-0.5"), LocalDateTimeUtils.getDaysBetween(beginTime, beginTime.minusHours(12), 1));
        assertEquals(new BigDecimal("0.50"), LocalDateTimeUtils.getDaysBetween(beginTime, beginTime.plusHours(12), 2));
        assertNull(LocalDateTimeUtils.getDaysBetween(null, beginTime, 1));
        assertNull(LocalDateTimeUtils.getDaysBetween(beginTime, null, 1));
    }

    @Test
    public void testGetDaysBetweenCeiling() {
        // 準備引數
        LocalDateTime beginTime = LocalDateTime.of(2026, 12, 31, 23, 0);

        // 呼叫，並斷言：按時長取整，不因跨午夜額外增加一天
        assertEquals(0, LocalDateTimeUtils.getDaysBetweenCeiling(beginTime, beginTime));
        assertEquals(1, LocalDateTimeUtils.getDaysBetweenCeiling(beginTime, beginTime.plusHours(2)));
        assertEquals(1, LocalDateTimeUtils.getDaysBetweenCeiling(beginTime, beginTime.plusDays(1)));
        assertEquals(2, LocalDateTimeUtils.getDaysBetweenCeiling(beginTime, beginTime.plusDays(1).plusNanos(1_000_000)));
        assertEquals(2, LocalDateTimeUtils.getDaysBetweenCeiling(beginTime, beginTime.plusHours(26)));
        assertEquals(0, LocalDateTimeUtils.getDaysBetweenCeiling(beginTime, beginTime.minusHours(2)));
        assertEquals(-1, LocalDateTimeUtils.getDaysBetweenCeiling(beginTime, beginTime.minusHours(26)));
        assertNull(LocalDateTimeUtils.getDaysBetweenCeiling(null, beginTime));
        assertNull(LocalDateTimeUtils.getDaysBetweenCeiling(beginTime, null));
    }

    @Test
    public void testGetDaysBetweenInclusive() {
        // 準備引數
        LocalDateTime beginTime = LocalDateTime.of(2026, 12, 31, 23, 0);
        LocalDateTime endTime = LocalDateTime.of(2027, 1, 2, 1, 0);

        // 呼叫，並斷言：按自然日計算，包含首尾日期
        assertEquals(3, LocalDateTimeUtils.getDaysBetweenInclusive(beginTime, endTime));
        assertEquals(1, LocalDateTimeUtils.getDaysBetweenInclusive(beginTime, beginTime.minusHours(1)));
        assertEquals(-1, LocalDateTimeUtils.getDaysBetweenInclusive(endTime, beginTime));
        assertNull(LocalDateTimeUtils.getDaysBetweenInclusive(null, endTime));
        assertNull(LocalDateTimeUtils.getDaysBetweenInclusive(beginTime, null));
        assertEquals(3, LocalDateTimeUtils.getDaysBetweenInclusive(
                LocalDateTime.of(2024, 2, 28, 0, 0), LocalDateTime.of(2024, 3, 1, 0, 0)));
    }

    @Test
    public void testDateCompare() {
        // 準備引數
        LocalDate firstDate = LocalDate.of(2026, 7, 23);
        LocalDate secondDate = LocalDate.of(2026, 7, 24);

        // 呼叫，並斷言
        assertTrue(LocalDateTimeUtils.isBeforeOrEqual(firstDate, secondDate));
        assertTrue(LocalDateTimeUtils.isBeforeOrEqual(secondDate, secondDate));
        assertFalse(LocalDateTimeUtils.isBeforeOrEqual(secondDate, firstDate));
        assertTrue(LocalDateTimeUtils.isAfterOrEqual(secondDate, firstDate));
        assertTrue(LocalDateTimeUtils.isAfterOrEqual(secondDate, secondDate));
        assertFalse(LocalDateTimeUtils.isAfterOrEqual(firstDate, secondDate));
    }

    @Test
    public void testDateTimeCompare() {
        // 準備引數
        LocalDateTime firstTime = LocalDateTime.of(2026, 7, 24, 9, 0);
        LocalDateTime secondTime = LocalDateTime.of(2026, 7, 24, 18, 0);

        // 呼叫，並斷言
        assertTrue(LocalDateTimeUtils.isBeforeOrEqual(firstTime, secondTime));
        assertTrue(LocalDateTimeUtils.isBeforeOrEqual(secondTime, secondTime));
        assertFalse(LocalDateTimeUtils.isBeforeOrEqual(secondTime, firstTime));
        assertTrue(LocalDateTimeUtils.isAfterOrEqual(secondTime, firstTime));
        assertTrue(LocalDateTimeUtils.isAfterOrEqual(secondTime, secondTime));
        assertFalse(LocalDateTimeUtils.isAfterOrEqual(firstTime, secondTime));
    }

    @Test
    public void testIsTimeRangeValid() {
        // 準備引數
        LocalDateTime beginTime = LocalDateTime.of(2026, 7, 24, 9, 0);
        LocalDateTime endTime = LocalDateTime.of(2026, 7, 24, 18, 0);

        // 呼叫，並斷言
        assertTrue(LocalDateTimeUtils.isTimeRangeValid(beginTime, endTime));
        assertFalse(LocalDateTimeUtils.isTimeRangeValid(beginTime, beginTime));
        assertFalse(LocalDateTimeUtils.isTimeRangeValid(endTime, beginTime));
        assertFalse(LocalDateTimeUtils.isTimeRangeValid(null, endTime));
        assertFalse(LocalDateTimeUtils.isTimeRangeValid(beginTime, null));
    }

    @Test
    public void testIsTimeRangePresent() {
        // 準備引數
        LocalDateTime time = LocalDateTime.of(2026, 7, 24, 9, 0);

        // 呼叫，並斷言：空陣列和雙空邊界都不是有效範圍
        assertFalse(LocalDateTimeUtils.isTimeRangePresent(null));
        assertFalse(LocalDateTimeUtils.isTimeRangePresent(new LocalDateTime[0]));
        assertFalse(LocalDateTimeUtils.isTimeRangePresent(new LocalDateTime[]{null, null}));

        // 呼叫，並斷言：單邊或雙邊存在即為有效範圍
        assertTrue(LocalDateTimeUtils.isTimeRangePresent(new LocalDateTime[]{time}));
        assertTrue(LocalDateTimeUtils.isTimeRangePresent(new LocalDateTime[]{null, time}));
        assertTrue(LocalDateTimeUtils.isTimeRangePresent(new LocalDateTime[]{time, time.plusHours(1)}));
    }

    @Test
    public void testGetDayTime() {
        // 準備引數
        LocalDate date = LocalDate.of(2026, 7, 24);
        LocalDateTime time = date.atTime(15, 30);

        // 呼叫，並斷言
        assertEquals(LocalDateTime.of(2026, 7, 24, 0, 0),
                LocalDateTimeUtils.getDayBeginTime(date));
        assertEquals(LocalDateTime.of(2026, 7, 24, 0, 0),
                LocalDateTimeUtils.getDayBeginTime(time));
        assertNull(LocalDateTimeUtils.getDayBeginTime((LocalDateTime) null));
        assertEquals(LocalDateTime.of(date, LocalTime.MAX),
                LocalDateTimeUtils.getDayEndTime(date));
        assertEquals(LocalDateTime.of(date, LocalTime.MAX),
                LocalDateTimeUtils.getDayEndTime(time));
        assertNull(LocalDateTimeUtils.getDayEndTime((LocalDateTime) null));
        assertNull(LocalDateTimeUtils.getDayEndTime((LocalDate) null));
    }

    @Test
    public void testGetDateTimeRange() {
        // 準備引數
        LocalDate beginDate = LocalDate.of(2026, 7, 1);
        LocalDate endDate = LocalDate.of(2026, 7, 31);

        // 呼叫，並斷言：左右兩端均為閉區間邊界
        LocalDateTime[] result = LocalDateTimeUtils.getDateTimeRange(beginDate, endDate);
        assertEquals(beginDate.atStartOfDay(), result[0]);
        assertEquals(endDate.atTime(LocalTime.MAX), result[1]);

        // 呼叫，並斷言：支援單邊範圍
        result = LocalDateTimeUtils.getDateTimeRange(beginDate, null);
        assertEquals(beginDate.atStartOfDay(), result[0]);
        assertNull(result[1]);
        result = LocalDateTimeUtils.getDateTimeRange(null, endDate);
        assertNull(result[0]);
        assertEquals(endDate.atTime(LocalTime.MAX), result[1]);

        // 呼叫，並斷言：兩個邊界都為空時不生成範圍
        assertNull(LocalDateTimeUtils.getDateTimeRange(null, null));
    }

    @Test
    public void testGetMonthDateTimeRange() {
        // 呼叫：閏年二月
        LocalDateTime[] result = LocalDateTimeUtils.getMonthDateTimeRange(2024, 2);

        // 斷言：完整包含閏年二月的首尾時刻
        assertEquals(LocalDateTime.of(2024, 2, 1, 0, 0), result[0]);
        assertEquals(LocalDate.of(2024, 2, 29).atTime(LocalTime.MAX), result[1]);
    }

    @Test
    public void testGetMonthBeginTime() {
        // 準備引數
        YearMonth month = YearMonth.of(2026, 12);

        // 呼叫，並斷言
        assertEquals(LocalDateTime.of(2026, 12, 1, 0, 0),
                LocalDateTimeUtils.getMonthBeginTime(month));
        assertEquals(LocalDateTime.of(2027, 1, 1, 0, 0),
                LocalDateTimeUtils.getNextMonthBeginTime(month));
    }

    @Test
    public void testIsBetween() {
        // 準備引數
        LocalDate beginDate = LocalDate.of(2026, 7, 23);
        LocalDate endDate = LocalDate.of(2026, 7, 25);
        LocalDateTime beginTime = beginDate.atTime(9, 0);
        LocalDateTime endTime = beginDate.atTime(18, 0);

        // 呼叫，並斷言：日期閉區間
        assertTrue(LocalDateTimeUtils.isBetween(beginDate, endDate, beginDate));
        assertTrue(LocalDateTimeUtils.isBetween(beginDate, endDate, LocalDate.of(2026, 7, 24)));
        assertTrue(LocalDateTimeUtils.isBetween(beginDate, endDate, endDate));
        assertFalse(LocalDateTimeUtils.isBetween(beginDate, endDate, LocalDate.of(2026, 7, 26)));
        assertFalse(LocalDateTimeUtils.isBetween(beginDate, endDate, null));
        assertFalse(LocalDateTimeUtils.isNotBetween(beginDate, endDate, beginDate));
        assertTrue(LocalDateTimeUtils.isNotBetween(beginDate, endDate, LocalDate.of(2026, 7, 26)));
        assertTrue(LocalDateTimeUtils.isNotBetween(beginDate, endDate, null));

        // 呼叫，並斷言：時間閉區間
        assertTrue(LocalDateTimeUtils.isBetween(beginTime, endTime, beginTime));
        assertTrue(LocalDateTimeUtils.isBetween(beginTime, endTime, beginDate.atTime(12, 0)));
        assertTrue(LocalDateTimeUtils.isBetween(beginTime, endTime, endTime));
        assertFalse(LocalDateTimeUtils.isBetween(beginTime, endTime, beginDate.atTime(18, 1)));
        assertFalse(LocalDateTimeUtils.isBetween(beginTime, endTime, (LocalDateTime) null));
        assertFalse(LocalDateTimeUtils.isNotBetween(beginTime, endTime, endTime));
        assertTrue(LocalDateTimeUtils.isNotBetween(beginTime, endTime, beginDate.atTime(18, 1)));
        assertTrue(LocalDateTimeUtils.isNotBetween(beginTime, endTime, null));
    }

    @Test
    public void testIsClosedRangeOverlap() {
        // 準備引數
        LocalDateTime firstBeginTime = LocalDateTime.of(2026, 7, 24, 9, 0);
        LocalDateTime firstEndTime = LocalDateTime.of(2026, 7, 24, 12, 0);

        // 呼叫，並斷言：首尾相接屬於閉區間重疊
        assertTrue(LocalDateTimeUtils.isClosedRangeOverlap(
                firstBeginTime, firstEndTime, firstEndTime, firstEndTime.plusHours(1)));
        assertTrue(LocalDateTimeUtils.isClosedRangeOverlap(
                firstBeginTime, firstEndTime, firstBeginTime.minusHours(1), firstBeginTime));
        assertFalse(LocalDateTimeUtils.isClosedRangeOverlap(
                firstBeginTime, firstEndTime, firstEndTime.plusNanos(1), firstEndTime.plusHours(1)));
        assertFalse(LocalDateTimeUtils.isClosedRangeOverlap(
                firstBeginTime, firstEndTime, null, firstEndTime));
    }

    @Test
    public void testSubtractTimeRanges() {
        // 準備引數
        LocalDate date = LocalDate.of(2026, 7, 24);
        TimeRange sourceRange = new TimeRange(date.atTime(9, 0), date.atTime(18, 0));

        // 呼叫：扣除原時段中間的一段
        List<TimeRange> result = LocalDateTimeUtils.subtractTimeRanges(
                Collections.singletonList(sourceRange),
                new TimeRange(date.atTime(12, 0), date.atTime(13, 0)));

        // 斷言：原時段被拆分為兩段
        assertEquals(2, result.size());
        assertTimeRange(CollUtil.getFirst(result), date.atTime(9, 0), date.atTime(12, 0));
        assertTimeRange(result.get(1), date.atTime(13, 0), date.atTime(18, 0));

        // 呼叫，並斷言：扣除時段完整覆蓋原時段
        result = LocalDateTimeUtils.subtractTimeRanges(
                Collections.singletonList(sourceRange),
                new TimeRange(date.atTime(8, 0), date.atTime(19, 0)));
        assertTrue(result.isEmpty());

        // 呼叫：扣除時段與原時段首尾相接
        result = LocalDateTimeUtils.subtractTimeRanges(
                Collections.singletonList(sourceRange),
                new TimeRange(date.atTime(18, 0), date.atTime(19, 0)));
        // 斷言：兩個時段僅首尾相接，沒有正時長交集，原時段保持不變
        assertEquals(1, result.size());
        assertTimeRange(CollUtil.getFirst(result), date.atTime(9, 0), date.atTime(18, 0));
    }

    @Test
    public void testMergeTimeRanges() {
        // 準備引數
        LocalDate date = LocalDate.of(2026, 7, 24);
        List<TimeRange> timeRanges = Arrays.asList(
                new TimeRange(date.atTime(13, 0), date.atTime(14, 0)),
                new TimeRange(date.atTime(9, 0), date.atTime(11, 0)),
                new TimeRange(date.atTime(10, 0), date.atTime(13, 0)),
                new TimeRange(date.atTime(16, 0), date.atTime(17, 0)));

        // 呼叫
        List<TimeRange> result = LocalDateTimeUtils.mergeTimeRanges(timeRanges);

        // 斷言：重疊或首尾相接的時段被合併，獨立時段保持不變
        assertEquals(2, result.size());
        assertTimeRange(CollUtil.getFirst(result), date.atTime(9, 0), date.atTime(14, 0));
        assertTimeRange(result.get(1), date.atTime(16, 0), date.atTime(17, 0));
        // 呼叫，並斷言：空列表
        assertTrue(LocalDateTimeUtils.mergeTimeRanges(Collections.emptyList()).isEmpty());
    }

    @Test
    public void testIntersectTimeRanges() {
        // 準備引數
        LocalDate date = LocalDate.of(2026, 7, 24);
        List<TimeRange> firstRanges = Arrays.asList(
                new TimeRange(date.atTime(9, 0), date.atTime(12, 0)),
                new TimeRange(date.atTime(13, 0), date.atTime(18, 0)));
        List<TimeRange> secondRanges = Arrays.asList(
                new TimeRange(date.atTime(10, 0), date.atTime(14, 0)),
                new TimeRange(date.atTime(17, 0), date.atTime(19, 0)));

        // 呼叫
        List<TimeRange> result = LocalDateTimeUtils.intersectTimeRanges(firstRanges, secondRanges);

        // 斷言
        assertEquals(3, result.size());
        assertTimeRange(CollUtil.getFirst(result), date.atTime(10, 0), date.atTime(12, 0));
        assertTimeRange(result.get(1), date.atTime(13, 0), date.atTime(14, 0));
        assertTimeRange(result.get(2), date.atTime(17, 0), date.atTime(18, 0));
        // 呼叫，並斷言：兩個時段僅首尾相接時不生成零時長交集
        assertNull(LocalDateTimeUtils.intersectTimeRange(
                new TimeRange(date.atTime(9, 0), date.atTime(10, 0)),
                new TimeRange(date.atTime(10, 0), date.atTime(11, 0))));
    }

    @Test
    public void testCalculateDurationMinutes() {
        // 準備引數
        LocalDate date = LocalDate.of(2026, 7, 24);
        List<TimeRange> timeRanges = Arrays.asList(
                new TimeRange(date.atTime(9, 0), date.atTime(10, 0)),
                new TimeRange(date.atTime(13, 0), date.atTime(14, 30)));

        // 呼叫，並斷言
        assertEquals(150, LocalDateTimeUtils.calculateDurationMinutes(timeRanges));
        // 呼叫，並斷言：空列表
        assertEquals(0, LocalDateTimeUtils.calculateDurationMinutes(Collections.emptyList()));
    }

    @Test
    public void testBuildDailyTimeRanges() {
        // 準備引數
        LocalDate beginDate = LocalDate.of(2026, 7, 24);
        LocalDate endDate = LocalDate.of(2026, 7, 25);

        // 呼叫：構建跨天時間範圍
        List<TimeRange> result = LocalDateTimeUtils.buildDailyTimeRanges(
                beginDate, endDate, LocalTime.of(22, 0), LocalTime.of(6, 0));

        // 斷言
        assertEquals(2, result.size());
        assertTimeRange(CollUtil.getFirst(result), beginDate.atTime(22, 0), beginDate.plusDays(1).atTime(6, 0));
        assertTimeRange(result.get(1), endDate.atTime(22, 0), endDate.plusDays(1).atTime(6, 0));

        // 呼叫：每日開始和結束時刻相同
        result = LocalDateTimeUtils.buildDailyTimeRanges(
                beginDate, beginDate, LocalTime.of(9, 0), LocalTime.of(9, 0));
        // 斷言：按完整一天處理
        assertEquals(1, result.size());
        assertTimeRange(CollUtil.getFirst(result), beginDate.atTime(9, 0), beginDate.plusDays(1).atTime(9, 0));

        // 呼叫，並斷言：開始日期晚於結束日期
        assertTrue(LocalDateTimeUtils.buildDailyTimeRanges(
                endDate, beginDate, LocalTime.of(9, 0), LocalTime.of(18, 0)).isEmpty());
    }

    @Test
    public void testFindDailyTimeRange() {
        // 準備引數
        LocalDate date = LocalDate.of(2026, 7, 8);

        // 呼叫，並斷言普通時間範圍的左右邊界
        TimeRange result = LocalDateTimeUtils.findDailyTimeRange(
                date, LocalTime.of(8, 0), LocalTime.of(10, 0), date.atTime(8, 0));
        assertEquals(date.atTime(8, 0), result.getStartTime());
        assertEquals(date.atTime(10, 0), result.getEndTime());
        assertNotNull(LocalDateTimeUtils.findDailyTimeRange(
                date, LocalTime.of(8, 0), LocalTime.of(10, 0), date.atTime(10, 0)));

        // 呼叫，並斷言跨日時間範圍
        result = LocalDateTimeUtils.findDailyTimeRange(
                date, LocalTime.of(20, 0), LocalTime.of(6, 0), date.plusDays(1).atTime(5, 0));
        assertEquals(date.atTime(20, 0), result.getStartTime());
        assertEquals(date.plusDays(1).atTime(6, 0), result.getEndTime());
        assertNull(LocalDateTimeUtils.findDailyTimeRange(
                date, LocalTime.of(8, 0), LocalTime.of(10, 0), date.atTime(12, 0)));
    }

    @Test
    public void testPlusWorkdays() {
        // 準備引數：2026-10-23 為週五
        LocalDateTime friday = LocalDateTime.of(2026, 10, 23, 10, 0, 0);
        LocalDateTime saturday = LocalDateTime.of(2026, 10, 24, 15, 30, 0);

        // 呼叫，並斷言：起點當天不計入，跳過週六週日，保留時分秒
        assertEquals(LocalDateTime.of(2026, 10, 26, 10, 0, 0), LocalDateTimeUtils.plusWorkdays(friday, 1));
        assertEquals(LocalDateTime.of(2026, 10, 26, 15, 30, 0), LocalDateTimeUtils.plusWorkdays(saturday, 1));
        assertEquals(LocalDateTime.of(2026, 11, 3, 10, 0, 0), LocalDateTimeUtils.plusWorkdays(friday, 7));
        assertEquals(LocalDateTime.of(2026, 11, 13, 10, 0, 0), LocalDateTimeUtils.plusWorkdays(friday, 15));
        // 呼叫，並斷言：0 個工作日為起點本身，起點為空返回 null，負數丟擲異常
        assertEquals(friday, LocalDateTimeUtils.plusWorkdays(friday, 0));
        assertNull(LocalDateTimeUtils.plusWorkdays(null, 7));
        assertThrows(IllegalArgumentException.class, () -> LocalDateTimeUtils.plusWorkdays(friday, -1));
    }

    @Test
    public void testCountWorkdays() {
        // 準備引數：2026-10-23 為週五
        LocalDateTime friday = LocalDateTime.of(2026, 10, 23, 10, 0, 0);
        LocalDateTime saturday = LocalDateTime.of(2026, 10, 24, 15, 30, 0);
        LocalDateTime monday = LocalDateTime.of(2026, 10, 26, 9, 0, 0);

        // 呼叫，並斷言：起點當天不計入，週末不計入，按日期而非整 24 小時計算
        assertEquals(1, LocalDateTimeUtils.countWorkdays(friday, monday));
        assertEquals(7, LocalDateTimeUtils.countWorkdays(friday, LocalDateTime.of(2026, 11, 3, 8, 0, 0)));
        assertEquals(0, LocalDateTimeUtils.countWorkdays(friday, friday.plusHours(8)));
        assertEquals(0, LocalDateTimeUtils.countWorkdays(friday, saturday));
        // 呼叫，並斷言：終點早於起點或為空時為 0
        assertEquals(0, LocalDateTimeUtils.countWorkdays(monday, friday));
        assertEquals(0, LocalDateTimeUtils.countWorkdays(null, monday));
        assertEquals(0, LocalDateTimeUtils.countWorkdays(friday, null));
    }

    private static void assertTimeRange(TimeRange timeRange,
                                        LocalDateTime expectedStartTime,
                                        LocalDateTime expectedEndTime) {
        assertEquals(expectedStartTime, timeRange.getStartTime());
        assertEquals(expectedEndTime, timeRange.getEndTime());
    }

}
