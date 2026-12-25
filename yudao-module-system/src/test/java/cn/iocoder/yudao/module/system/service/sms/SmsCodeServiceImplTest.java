package cn.iocoder.yudao.module.system.service.sms;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.map.MapUtil;
import cn.iocoder.yudao.framework.common.exception.ServiceException;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbAndRedisUnitTest;
import cn.iocoder.yudao.module.system.api.sms.dto.code.SmsCodeSendReqDTO;
import cn.iocoder.yudao.module.system.api.sms.dto.code.SmsCodeUseReqDTO;
import cn.iocoder.yudao.module.system.api.sms.dto.code.SmsCodeValidateReqDTO;
import cn.iocoder.yudao.module.system.dal.dataobject.sms.SmsCodeDO;
import cn.iocoder.yudao.module.system.dal.mysql.sms.SmsCodeMapper;
import cn.iocoder.yudao.module.system.dal.redis.sms.SmsCodeRedisDAO;
import cn.iocoder.yudao.module.system.enums.sms.SmsSceneEnum;
import cn.iocoder.yudao.module.system.framework.sms.config.SmsCodeProperties;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static cn.hutool.core.date.DatePattern.PURE_DATE_PATTERN;
import static cn.hutool.core.util.RandomUtil.randomEle;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomPojo;
import static cn.iocoder.yudao.module.system.dal.redis.RedisKeyConstants.SMS_CODE_SEND_IP_COUNT;
import static cn.iocoder.yudao.module.system.dal.redis.RedisKeyConstants.SMS_CODE_SEND_IP_HOUR_COUNT;
import static cn.iocoder.yudao.module.system.dal.redis.RedisKeyConstants.SMS_CODE_VALIDATE_COUNT;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@Import({SmsCodeServiceImpl.class, SmsCodeRedisDAO.class})
public class SmsCodeServiceImplTest extends BaseDbAndRedisUnitTest {

    @Resource
    private SmsCodeServiceImpl smsCodeService;

    @Resource
    private SmsCodeMapper smsCodeMapper;
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @MockitoSpyBean
    private SmsCodeRedisDAO smsCodeRedisDAO;

    @MockitoBean
    private SmsCodeProperties smsCodeProperties;
    @MockitoBean
    private SmsSendService smsSendService;

    @BeforeEach
    public void setUp() {
        when(smsCodeProperties.getExpireTimes()).thenReturn(Duration.ofMinutes(5));
        when(smsCodeProperties.getSendFrequency()).thenReturn(Duration.ofMinutes(1));
        when(smsCodeProperties.getSendMaximumQuantityPerDay()).thenReturn(10);
        when(smsCodeProperties.getBeginCode()).thenReturn(9999);
        when(smsCodeProperties.getEndCode()).thenReturn(9999);
        when(smsCodeProperties.getSendMaximumQuantityPerIpPerDay()).thenReturn(20);
        when(smsCodeProperties.getSendMaximumQuantityPerIpPerHour()).thenReturn(10);
        when(smsCodeProperties.getValidateMaximumQuantity()).thenReturn(5);
    }

    @BeforeEach
    @AfterEach
    public void cleanSmsCodeKeys() {
        Set<String> keys = stringRedisTemplate.keys("sms_code_*");
        if (keys != null && !keys.isEmpty()) {
            stringRedisTemplate.delete(keys);
        }
    }

    @Test
    public void sendSmsCode_success() {
        // 準備引數
        SmsCodeSendReqDTO reqDTO = randomPojo(SmsCodeSendReqDTO.class, o -> {
            o.setMobile("15601691300");
            o.setScene(SmsSceneEnum.MEMBER_LOGIN.getScene());
        });

        // 呼叫
        smsCodeService.sendSmsCode(reqDTO);
        // 斷言 code 驗證碼
        SmsCodeDO smsCodeDO = smsCodeMapper.selectOne(null);
        assertPojoEquals(reqDTO, smsCodeDO);
        assertEquals("9999", smsCodeDO.getCode());
        assertEquals(1, smsCodeDO.getTodayIndex());
        assertFalse(smsCodeDO.getUsed());
        // 斷言呼叫
        verify(smsSendService).sendSingleSms(eq(reqDTO.getMobile()), isNull(), isNull(),
                eq("user-sms-login"), eq(MapUtil.of("code", "9999")));
    }

    @Test
    public void sendSmsCode_register() {
        // 準備引數
        SmsCodeSendReqDTO reqDTO = randomPojo(SmsCodeSendReqDTO.class, o -> {
            o.setMobile("15601691300");
            o.setScene(SmsSceneEnum.MEMBER_REGISTER.getScene());
        });

        // 呼叫
        smsCodeService.sendSmsCode(reqDTO);
        // 斷言 code 驗證碼
        SmsCodeDO smsCodeDO = smsCodeMapper.selectOne(null);
        assertPojoEquals(reqDTO, smsCodeDO);
        assertEquals("9999", smsCodeDO.getCode());
        assertEquals(1, smsCodeDO.getTodayIndex());
        assertFalse(smsCodeDO.getUsed());
        // 斷言呼叫
        verify(smsSendService).sendSingleSms(eq(reqDTO.getMobile()), isNull(), isNull(),
                eq("user-sms-register"), eq(MapUtil.of("code", "9999")));
    }

    @Test
    public void useSmsCode_registerSceneAndSingleUse() {
        // 準備引數
        SmsCodeUseReqDTO reqDTO = randomPojo(SmsCodeUseReqDTO.class, o -> {
            o.setMobile("15601691300");
            o.setScene(SmsSceneEnum.MEMBER_LOGIN.getScene());
            o.setCode("9999");
        });
        // mock 資料
        smsCodeMapper.insert(randomPojo(SmsCodeDO.class, o -> o.setMobile("15601691300")
                .setScene(SmsSceneEnum.MEMBER_REGISTER.getScene()).setCode("9999").setUsed(false)));

        // 呼叫，並斷言場景不匹配
        assertServiceException(() -> smsCodeService.useSmsCode(reqDTO),
                SMS_CODE_NOT_FOUND);

        // 呼叫
        reqDTO.setScene(SmsSceneEnum.MEMBER_REGISTER.getScene());
        smsCodeService.useSmsCode(reqDTO);
        // 斷言
        SmsCodeDO smsCodeDO = smsCodeMapper.selectOne(null);
        assertTrue(smsCodeDO.getUsed());
        assertNotNull(smsCodeDO.getUsedTime());
        assertEquals(reqDTO.getUsedIp(), smsCodeDO.getUsedIp());

        // 再次呼叫，並斷言已被使用
        assertServiceException(() -> smsCodeService.useSmsCode(reqDTO),
                SMS_CODE_USED);
    }

    @Test
    public void sendSmsCode_tooFast() {
        // 準備引數
        SmsCodeSendReqDTO reqDTO = randomPojo(SmsCodeSendReqDTO.class, o -> {
            o.setMobile("15601691300");
            o.setScene(SmsSceneEnum.MEMBER_LOGIN.getScene());
        });
        // mock 資料：同一場景剛傳送過
        SmsCodeDO smsCodeDO = randomPojo(SmsCodeDO.class, o -> o.setMobile("15601691300")
                .setScene(SmsSceneEnum.MEMBER_LOGIN.getScene()).setTodayIndex(1).setUsed(false)
                .setCreateTime(LocalDateTime.now()));
        smsCodeMapper.insert(smsCodeDO);

        // 呼叫，並斷言異常
        assertServiceException(() -> smsCodeService.sendSmsCode(reqDTO),
                SMS_CODE_SEND_TOO_FAST);
    }

    @Test
    public void sendSmsCode_exceedDay() {
        // mock 資料
        SmsCodeDO smsCodeDO = randomPojo(SmsCodeDO.class,
                o -> o.setMobile("15601691300").setTodayIndex(10).setUsed(false).setCreateTime(LocalDateTime.now()));
        smsCodeMapper.insert(smsCodeDO);
        // 準備引數
        SmsCodeSendReqDTO reqDTO = randomPojo(SmsCodeSendReqDTO.class, o -> {
            o.setMobile("15601691300");
            o.setScene(SmsSceneEnum.MEMBER_LOGIN.getScene());
        });
        when(smsCodeProperties.getSendFrequency()).thenReturn(Duration.ofMillis(0));

        // 呼叫，並斷言異常
        assertServiceException(() -> smsCodeService.sendSmsCode(reqDTO),
                SMS_CODE_EXCEED_SEND_MAXIMUM_QUANTITY_PER_DAY);
    }

    @Test
    public void sendSmsCode_sendFrequencyByScene() {
        // 呼叫：登入、註冊場景連續傳送，互不限制傳送間隔
        smsCodeService.sendSmsCode(buildSendReqDTO("15601691300", SmsSceneEnum.MEMBER_LOGIN, "10.0.0.1"));
        smsCodeService.sendSmsCode(buildSendReqDTO("15601691300", SmsSceneEnum.MEMBER_REGISTER, "10.0.0.1"));
        // 呼叫，並斷言異常：中間插入註冊場景後，登入場景仍按其最後一條限制傳送間隔
        assertServiceException(() -> smsCodeService.sendSmsCode(
                buildSendReqDTO("15601691300", SmsSceneEnum.MEMBER_LOGIN, "10.0.0.1")), SMS_CODE_SEND_TOO_FAST);
        // 斷言：當天序號按手機號碼跨場景累加，被拒絕的請求不落庫、不傳送
        assertEquals(2L, smsCodeMapper.selectCount());
        SmsCodeDO lastSmsCode = smsCodeMapper.selectLastByMobile("15601691300", null, null);
        assertEquals(SmsSceneEnum.MEMBER_REGISTER.getScene(), lastSmsCode.getScene());
        assertEquals(2, lastSmsCode.getTodayIndex());
        verify(smsSendService, times(2)).sendSingleSms(any(), isNull(), isNull(), any(), any());
    }

    @Test
    public void sendSmsCode_exceedDayAcrossScene() {
        // mock 資料：註冊場景剛傳送過，且手機號碼當天已達上限
        smsCodeMapper.insert(randomPojo(SmsCodeDO.class, o -> o.setId(null).setMobile("15601691300")
                .setScene(SmsSceneEnum.MEMBER_REGISTER.getScene()).setTodayIndex(10).setUsed(false)
                .setCreateTime(LocalDateTime.now())));

        // 呼叫，並斷言異常：換成登入場景不受傳送間隔限制，但仍受手機號碼當天上限限制
        assertServiceException(() -> smsCodeService.sendSmsCode(
                        buildSendReqDTO("15601691300", SmsSceneEnum.MEMBER_LOGIN, "10.0.0.1")),
                SMS_CODE_EXCEED_SEND_MAXIMUM_QUANTITY_PER_DAY);
        // 斷言：不落庫、不傳送，也不佔用 IP 額度
        assertEquals(1L, smsCodeMapper.selectCount());
        verify(smsSendService, never()).sendSingleSms(any(), any(), any(), any(), any());
        assertFalse(stringRedisTemplate.hasKey(buildSendIpDayKey("10.0.0.1")));
        assertFalse(stringRedisTemplate.hasKey(buildSendIpHourKey("10.0.0.1")));
    }

    @Test
    public void testUseSmsCode_success() {
        // 準備引數
        SmsCodeUseReqDTO reqDTO = randomPojo(SmsCodeUseReqDTO.class, o -> {
            o.setMobile("15601691300");
            o.setScene(randomEle(SmsSceneEnum.values()).getScene());
        });
        smsCodeMapper.insert(randomPojo(SmsCodeDO.class, o -> {
            o.setMobile(reqDTO.getMobile()).setScene(reqDTO.getScene())
                    .setCode(reqDTO.getCode()).setUsed(false);
        }));

        // 呼叫
        smsCodeService.useSmsCode(reqDTO);
        // 斷言
        SmsCodeDO smsCodeDO = smsCodeMapper.selectOne(null);
        assertTrue(smsCodeDO.getUsed());
        assertNotNull(smsCodeDO.getUsedTime());
        assertEquals(reqDTO.getUsedIp(), smsCodeDO.getUsedIp());
    }

    @Test
    public void testUseSmsCode_concurrentUseOnlyOneSucceeds() throws Exception {
        // 準備引數：同一驗證碼的兩次使用
        SmsCodeUseReqDTO reqDTO = randomPojo(SmsCodeUseReqDTO.class, o -> {
            o.setMobile("15601691300");
            o.setScene(SmsSceneEnum.MEMBER_LOGIN.getScene());
            o.setCode("9999");
        });
        smsCodeMapper.insert(randomPojo(SmsCodeDO.class, o -> o.setId(null).setMobile(reqDTO.getMobile())
                .setScene(reqDTO.getScene()).setCode("9999").setUsed(false).setCreateTime(LocalDateTime.now())));
        // 第一次使用驗證透過（已讀到未使用）後停住，等第二次使用完成後再認領
        CountDownLatch firstValidated = new CountDownLatch(1);
        CountDownLatch secondUsed = new CountDownLatch(1);
        doAnswer(invocation -> {
            if (firstValidated.getCount() > 0) {
                firstValidated.countDown();
                assertTrue(secondUsed.await(10, TimeUnit.SECONDS));
            }
            return invocation.callRealMethod();
        }).when(smsCodeRedisDAO).releaseValidateCount(anyLong());

        // 呼叫：第一次在另一執行緒使用，第二次在其驗證透過、認領之前完成使用
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<?> first = executor.submit(() -> smsCodeService.useSmsCode(reqDTO));
            assertTrue(firstValidated.await(10, TimeUnit.SECONDS));
            smsCodeService.useSmsCode(reqDTO);
            secondUsed.countDown();

            // 斷言：第一次雖已驗證透過，按未使用條件認領失敗，按已使用拒絕，不會重複消費
            ExecutionException ex = assertThrows(ExecutionException.class, () -> first.get(30, TimeUnit.SECONDS));
            ServiceException cause = assertInstanceOf(ServiceException.class, ex.getCause());
            assertEquals(SMS_CODE_USED.getCode(), cause.getCode());
        } finally {
            executor.shutdownNow();
        }
        assertTrue(smsCodeMapper.selectOne(null).getUsed());
    }

    @Test
    public void validateSmsCode_success() {
        // 準備引數
        SmsCodeValidateReqDTO reqDTO = randomPojo(SmsCodeValidateReqDTO.class, o -> {
            o.setMobile("15601691300");
            o.setScene(randomEle(SmsSceneEnum.values()).getScene());
        });
        smsCodeMapper.insert(randomPojo(SmsCodeDO.class, o -> o.setMobile(reqDTO.getMobile())
                .setScene(reqDTO.getScene()).setCode(reqDTO.getCode()).setUsed(false)));

        // 呼叫
        smsCodeService.validateSmsCode(reqDTO);
    }

    @Test
    public void validateSmsCode_notFound() {
        // 準備引數
        SmsCodeValidateReqDTO reqDTO = randomPojo(SmsCodeValidateReqDTO.class, o -> {
            o.setMobile("15601691300");
            o.setScene(randomEle(SmsSceneEnum.values()).getScene());
        });

        // 呼叫，並斷言異常
        assertServiceException(() -> smsCodeService.validateSmsCode(reqDTO),
                SMS_CODE_NOT_FOUND);
    }

    @Test
    public void validateSmsCode_expired() {
        // 準備引數
        SmsCodeValidateReqDTO reqDTO = randomPojo(SmsCodeValidateReqDTO.class, o -> {
            o.setMobile("15601691300");
            o.setScene(randomEle(SmsSceneEnum.values()).getScene());
        });
        smsCodeMapper.insert(randomPojo(SmsCodeDO.class, o -> o.setMobile(reqDTO.getMobile())
                .setScene(reqDTO.getScene()).setCode(reqDTO.getCode()).setUsed(false)
                .setCreateTime(LocalDateTime.now().minusMinutes(6))));

        // 呼叫，並斷言異常
        assertServiceException(() -> smsCodeService.validateSmsCode(reqDTO),
                SMS_CODE_EXPIRED);
    }

    @Test
    public void validateSmsCode_used() {
        // 準備引數
        SmsCodeValidateReqDTO reqDTO = randomPojo(SmsCodeValidateReqDTO.class, o -> {
            o.setMobile("15601691300");
            o.setScene(randomEle(SmsSceneEnum.values()).getScene());
        });
        smsCodeMapper.insert(randomPojo(SmsCodeDO.class, o -> o.setMobile(reqDTO.getMobile())
                .setScene(reqDTO.getScene()).setCode(reqDTO.getCode()).setUsed(true)
                .setCreateTime(LocalDateTime.now())));

        // 呼叫，並斷言異常
        assertServiceException(() -> smsCodeService.validateSmsCode(reqDTO),
                SMS_CODE_USED);
    }

    @Test
    public void sendSmsCode_exceedIpPerDay() {
        // mock 方法：每個 IP 每日最多傳送 2 條
        when(smsCodeProperties.getSendMaximumQuantityPerIpPerDay()).thenReturn(2);

        // 呼叫：同一 IP 向不同手機號碼傳送
        smsCodeService.sendSmsCode(buildSendReqDTO("15601691301", "10.0.0.1"));
        smsCodeService.sendSmsCode(buildSendReqDTO("15601691302", "10.0.0.1"));
        // 呼叫，並斷言異常：第三個手機號碼被拒絕，且不落庫、不傳送
        assertServiceException(() -> smsCodeService.sendSmsCode(buildSendReqDTO("15601691303", "10.0.0.1")),
                SMS_CODE_EXCEED_SEND_MAXIMUM_QUANTITY_PER_IP_PER_DAY);
        assertEquals(2L, smsCodeMapper.selectCount());
        verify(smsSendService, times(2)).sendSingleSms(any(), isNull(), isNull(), any(), any());
        // 斷言：計數按自然日設定有效期；當日超限時不佔用小時額度
        String redisKey = buildSendIpDayKey("10.0.0.1");
        assertEquals("2", stringRedisTemplate.opsForValue().get(redisKey));
        assertEquals("2", stringRedisTemplate.opsForValue().get(buildSendIpHourKey("10.0.0.1")));
        Long ttl = stringRedisTemplate.getExpire(redisKey, TimeUnit.SECONDS);
        assertNotNull(ttl);
        assertTrue(ttl > 0 && ttl <= Duration.ofDays(1).getSeconds());

        // 呼叫：其它 IP 不受影響
        smsCodeService.sendSmsCode(buildSendReqDTO("15601691303", "10.0.0.2"));
        assertEquals(3L, smsCodeMapper.selectCount());
    }

    @Test
    public void sendSmsCode_exceedIpPerHour() {
        // mock 方法：每個 IP 每日最多傳送 3 條、每小時最多傳送 2 條
        when(smsCodeProperties.getSendMaximumQuantityPerIpPerDay()).thenReturn(3);
        when(smsCodeProperties.getSendMaximumQuantityPerIpPerHour()).thenReturn(2);

        // 呼叫：同一 IP 向不同手機號碼傳送
        smsCodeService.sendSmsCode(buildSendReqDTO("15601691301", "10.0.0.1"));
        smsCodeService.sendSmsCode(buildSendReqDTO("15601691302", "10.0.0.1"));
        // 呼叫，並斷言異常：換手機號碼仍被小時數量拒絕，且不落庫、不傳送
        assertServiceException(() -> smsCodeService.sendSmsCode(buildSendReqDTO("15601691303", "10.0.0.1")),
                SMS_CODE_EXCEED_SEND_MAXIMUM_QUANTITY_PER_IP_PER_HOUR);
        assertEquals(2L, smsCodeMapper.selectCount());
        verify(smsSendService, times(2)).sendSingleSms(any(), isNull(), isNull(), any(), any());
        // 斷言：小時超限時歸還已佔用的當日額度；小時計數按自然小時設定有效期
        assertEquals("2", stringRedisTemplate.opsForValue().get(buildSendIpDayKey("10.0.0.1")));
        String hourKey = buildSendIpHourKey("10.0.0.1");
        assertEquals("2", stringRedisTemplate.opsForValue().get(hourKey));
        Long ttl = stringRedisTemplate.getExpire(hourKey, TimeUnit.SECONDS);
        assertNotNull(ttl);
        assertTrue(ttl > 0 && ttl <= Duration.ofHours(1).getSeconds());

        // 呼叫：其它 IP 的小時數量獨立
        smsCodeService.sendSmsCode(buildSendReqDTO("15601691303", "10.0.0.2"));
        assertEquals(3L, smsCodeMapper.selectCount());

        // 呼叫：進入下一個小時（清理小時計數模擬）後，被歸還的當日額度仍可使用，用完後被當日數量拒絕
        deleteSendIpHourKeys();
        smsCodeService.sendSmsCode(buildSendReqDTO("15601691304", "10.0.0.1"));
        assertEquals("3", stringRedisTemplate.opsForValue().get(buildSendIpDayKey("10.0.0.1")));
        assertServiceException(() -> smsCodeService.sendSmsCode(buildSendReqDTO("15601691305", "10.0.0.1")),
                SMS_CODE_EXCEED_SEND_MAXIMUM_QUANTITY_PER_IP_PER_DAY);
        assertEquals(4L, smsCodeMapper.selectCount());
    }

    @Test
    public void sendSmsCode_hourNotBypassDay() {
        // mock 方法：每個 IP 每日最多傳送 2 條、每小時最多傳送 10 條
        when(smsCodeProperties.getSendMaximumQuantityPerIpPerDay()).thenReturn(2);
        when(smsCodeProperties.getSendMaximumQuantityPerIpPerHour()).thenReturn(10);
        smsCodeService.sendSmsCode(buildSendReqDTO("15601691301", "10.0.0.1"));
        smsCodeService.sendSmsCode(buildSendReqDTO("15601691302", "10.0.0.1"));

        // 呼叫，並斷言異常：進入下一個小時（清理小時計數模擬），小時額度重新計算，但仍受當日數量限制
        deleteSendIpHourKeys();
        assertServiceException(() -> smsCodeService.sendSmsCode(buildSendReqDTO("15601691303", "10.0.0.1")),
                SMS_CODE_EXCEED_SEND_MAXIMUM_QUANTITY_PER_IP_PER_DAY);
        assertEquals(2L, smsCodeMapper.selectCount());
        // 斷言：當日超限時不佔用小時額度
        assertFalse(stringRedisTemplate.hasKey(buildSendIpHourKey("10.0.0.1")));
    }

    @Test
    public void sendSmsCode_tooFastNotConsumeIpCount() {
        // mock 方法：每個 IP 每日、每小時最多傳送 1 條
        when(smsCodeProperties.getSendMaximumQuantityPerIpPerDay()).thenReturn(1);
        when(smsCodeProperties.getSendMaximumQuantityPerIpPerHour()).thenReturn(1);
        // mock 資料：手機號碼同一場景剛傳送過
        smsCodeMapper.insert(randomPojo(SmsCodeDO.class, o -> o.setId(null).setMobile("15601691301")
                .setScene(SmsSceneEnum.MEMBER_LOGIN.getScene()).setTodayIndex(1).setCreateTime(LocalDateTime.now())));

        // 呼叫，並斷言異常：手機號碼維度拒絕
        assertServiceException(() -> smsCodeService.sendSmsCode(buildSendReqDTO("15601691301", "10.0.0.1")),
                SMS_CODE_SEND_TOO_FAST);
        assertFalse(stringRedisTemplate.hasKey(buildSendIpDayKey("10.0.0.1")));
        assertFalse(stringRedisTemplate.hasKey(buildSendIpHourKey("10.0.0.1")));
        // 呼叫：手機號碼維度被拒絕時不佔用 IP 額度，同一 IP 仍可向其它手機號碼傳送
        smsCodeService.sendSmsCode(buildSendReqDTO("15601691302", "10.0.0.1"));
        assertEquals(2L, smsCodeMapper.selectCount());
        assertEquals("1", stringRedisTemplate.opsForValue().get(buildSendIpDayKey("10.0.0.1")));
        assertEquals("1", stringRedisTemplate.opsForValue().get(buildSendIpHourKey("10.0.0.1")));
    }

    @Test
    public void validateSmsCode_exceedValidateMaximumQuantity() {
        // mock 資料
        SmsCodeDO smsCodeDO = insertSmsCode(1L, "9999");

        // 呼叫，並斷言異常：連續錯誤 5 次
        for (int i = 0; i < 5; i++) {
            assertServiceException(() -> smsCodeService.validateSmsCode(buildValidateReqDTO("1111")),
                    SMS_CODE_NOT_FOUND);
        }
        // 呼叫，並斷言異常：達到上限後，正確的驗證碼也被拒絕
        assertServiceException(() -> smsCodeService.validateSmsCode(buildValidateReqDTO("9999")),
                SMS_CODE_EXCEED_VALIDATE_MAXIMUM_QUANTITY);
        assertServiceException(() -> smsCodeService.useSmsCode(buildUseReqDTO("9999")),
                SMS_CODE_EXCEED_VALIDATE_MAXIMUM_QUANTITY);
        // 斷言：驗證碼未被使用，計數有效期與驗證碼有效期一致
        assertFalse(smsCodeMapper.selectById(smsCodeDO.getId()).getUsed());
        String redisKey = String.format(SMS_CODE_VALIDATE_COUNT, smsCodeDO.getId());
        assertEquals("5", stringRedisTemplate.opsForValue().get(redisKey));
        Long ttl = stringRedisTemplate.getExpire(redisKey, TimeUnit.SECONDS);
        assertNotNull(ttl);
        assertTrue(ttl > 0 && ttl <= Duration.ofMinutes(5).getSeconds());
    }

    @Test
    public void validateSmsCode_correctNotConsumeCount() {
        // mock 資料
        SmsCodeDO smsCodeDO = insertSmsCode(1L, "9999");

        // 呼叫：錯誤 4 次
        for (int i = 0; i < 4; i++) {
            assertServiceException(() -> smsCodeService.validateSmsCode(buildValidateReqDTO("1111")),
                    SMS_CODE_NOT_FOUND);
        }
        // 呼叫：多次正確驗證均透過，且不消耗次數
        for (int i = 0; i < 3; i++) {
            smsCodeService.validateSmsCode(buildValidateReqDTO("9999"));
        }
        assertEquals("4", stringRedisTemplate.opsForValue().get(String.format(SMS_CODE_VALIDATE_COUNT, smsCodeDO.getId())));
        // 呼叫：第 5 次錯誤後，正確的驗證碼被拒絕
        assertServiceException(() -> smsCodeService.validateSmsCode(buildValidateReqDTO("1111")),
                SMS_CODE_NOT_FOUND);
        assertServiceException(() -> smsCodeService.validateSmsCode(buildValidateReqDTO("9999")),
                SMS_CODE_EXCEED_VALIDATE_MAXIMUM_QUANTITY);
    }

    @Test
    public void validateSmsCode_resendResetCount() {
        // mock 資料：舊驗證碼錯誤次數達到上限
        insertSmsCode(1L, "1111");
        for (int i = 0; i < 5; i++) {
            assertServiceException(() -> smsCodeService.validateSmsCode(buildValidateReqDTO("0000")),
                    SMS_CODE_NOT_FOUND);
        }
        assertServiceException(() -> smsCodeService.validateSmsCode(buildValidateReqDTO("1111")),
                SMS_CODE_EXCEED_VALIDATE_MAXIMUM_QUANTITY);
        // mock 資料：重新傳送新的驗證碼
        SmsCodeDO newSmsCode = insertSmsCode(2L, "2222");

        // 呼叫：新驗證碼重新計數，可正常使用
        smsCodeService.validateSmsCode(buildValidateReqDTO("2222"));
        // 呼叫，並斷言異常：舊驗證碼不再有效
        assertServiceException(() -> smsCodeService.validateSmsCode(buildValidateReqDTO("1111")),
                SMS_CODE_NOT_FOUND);
        assertEquals("1", stringRedisTemplate.opsForValue().get(String.format(SMS_CODE_VALIDATE_COUNT, newSmsCode.getId())));
        smsCodeService.useSmsCode(buildUseReqDTO("2222"));
        assertTrue(smsCodeMapper.selectById(newSmsCode.getId()).getUsed());
    }

    @Test
    public void validateSmsCode_expiredOrUsedNotConsumeCount() {
        // mock 資料：已過期的驗證碼
        SmsCodeDO expiredSmsCode = insertSmsCode(1L, "9999", false, LocalDateTime.now().minusMinutes(6));
        // 呼叫，並斷言異常：錯誤的驗證碼也返回過期，且不計數
        assertServiceException(() -> smsCodeService.validateSmsCode(buildValidateReqDTO("1111")),
                SMS_CODE_EXPIRED);
        assertFalse(stringRedisTemplate.hasKey(String.format(SMS_CODE_VALIDATE_COUNT, expiredSmsCode.getId())));

        // mock 資料：已使用的驗證碼
        SmsCodeDO usedSmsCode = insertSmsCode(2L, "9999", true, LocalDateTime.now());
        // 呼叫，並斷言異常：錯誤的驗證碼也返回已使用，且不計數
        assertServiceException(() -> smsCodeService.validateSmsCode(buildValidateReqDTO("1111")),
                SMS_CODE_USED);
        assertFalse(stringRedisTemplate.hasKey(String.format(SMS_CODE_VALIDATE_COUNT, usedSmsCode.getId())));
    }

    private SmsCodeSendReqDTO buildSendReqDTO(String mobile, String ip) {
        return buildSendReqDTO(mobile, SmsSceneEnum.MEMBER_LOGIN, ip);
    }

    private SmsCodeSendReqDTO buildSendReqDTO(String mobile, SmsSceneEnum scene, String ip) {
        return new SmsCodeSendReqDTO().setMobile(mobile).setScene(scene.getScene()).setCreateIp(ip);
    }

    private String buildSendIpDayKey(String ip) {
        return String.format(SMS_CODE_SEND_IP_COUNT, DateUtil.format(LocalDateTime.now(), PURE_DATE_PATTERN), ip);
    }

    private String buildSendIpHourKey(String ip) {
        return String.format(SMS_CODE_SEND_IP_HOUR_COUNT, DateUtil.format(LocalDateTime.now(), "yyyyMMddHH"), ip);
    }

    /**
     * 刪除所有 IP 的每小時傳送計數，模擬進入下一個小時；每日計數保留
     */
    private void deleteSendIpHourKeys() {
        Set<String> keys = stringRedisTemplate.keys("sms_code_send_ip_hour_count:*");
        if (keys != null && !keys.isEmpty()) {
            stringRedisTemplate.delete(keys);
        }
    }

    private SmsCodeValidateReqDTO buildValidateReqDTO(String code) {
        return new SmsCodeValidateReqDTO().setMobile("15601691300")
                .setScene(SmsSceneEnum.MEMBER_LOGIN.getScene()).setCode(code);
    }

    private SmsCodeUseReqDTO buildUseReqDTO(String code) {
        return new SmsCodeUseReqDTO().setMobile("15601691300")
                .setScene(SmsSceneEnum.MEMBER_LOGIN.getScene()).setCode(code).setUsedIp("10.0.0.1");
    }

    private SmsCodeDO insertSmsCode(Long id, String code) {
        return insertSmsCode(id, code, false, LocalDateTime.now());
    }

    private SmsCodeDO insertSmsCode(Long id, String code, Boolean used, LocalDateTime createTime) {
        SmsCodeDO smsCodeDO = randomPojo(SmsCodeDO.class, o -> o.setId(id).setMobile("15601691300")
                .setScene(SmsSceneEnum.MEMBER_LOGIN.getScene()).setCode(code).setUsed(used)
                .setCreateTime(createTime));
        smsCodeMapper.insert(smsCodeDO);
        return smsCodeDO;
    }

}
