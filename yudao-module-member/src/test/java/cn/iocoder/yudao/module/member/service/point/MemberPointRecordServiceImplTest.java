package cn.iocoder.yudao.module.member.service.point;

import cn.iocoder.yudao.framework.common.biz.system.oauth2.OAuth2TokenCommonApi;
import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.mybatis.core.query.LambdaQueryWrapperX;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.member.controller.admin.point.vo.recrod.MemberPointRecordPageReqVO;
import cn.iocoder.yudao.module.member.controller.app.point.vo.AppMemberPointRecordPageReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.point.MemberPointRecordDO;
import cn.iocoder.yudao.module.member.dal.dataobject.user.MemberUserDO;
import cn.iocoder.yudao.module.member.dal.mysql.point.MemberPointRecordMapper;
import cn.iocoder.yudao.module.member.dal.mysql.user.MemberUserMapper;
import cn.iocoder.yudao.module.member.mq.producer.user.MemberUserProducer;
import cn.iocoder.yudao.module.member.service.user.MemberUserService;
import cn.iocoder.yudao.module.member.service.user.MemberUserServiceImpl;
import cn.iocoder.yudao.module.system.api.sms.SmsCodeApi;
import cn.iocoder.yudao.module.system.api.social.SocialClientApi;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;
import static cn.iocoder.yudao.framework.common.util.date.LocalDateTimeUtils.buildBetweenTime;
import static cn.iocoder.yudao.framework.common.util.date.LocalDateTimeUtils.buildTime;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomString;
import static cn.iocoder.yudao.module.member.enums.ErrorCodeConstants.USER_POINT_NOT_ENOUGH;
import static cn.iocoder.yudao.module.member.enums.point.MemberPointBizTypeEnum.ORDER_GIVE_CANCEL;
import static cn.iocoder.yudao.module.member.enums.point.MemberPointBizTypeEnum.ORDER_USE;
import static cn.iocoder.yudao.module.member.enums.point.MemberPointBizTypeEnum.SIGN;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * {@link MemberPointRecordServiceImpl} 的單元測試類
 *
 * @author 芋道原始碼
 */
@Import({MemberPointRecordServiceImpl.class, MemberUserServiceImpl.class})
public class MemberPointRecordServiceImplTest extends BaseDbUnitTest {

    @Resource
    private MemberPointRecordServiceImpl memberPointRecordService;

    @Resource
    private MemberUserMapper memberUserMapper;
    @Resource
    private MemberPointRecordMapper memberPointRecordMapper;
    @Resource
    private PlatformTransactionManager transactionManager;

    @MockitoSpyBean
    private MemberUserService memberUserService;
    @MockitoBean
    private SmsCodeApi smsCodeApi;
    @MockitoBean
    private SocialClientApi socialClientApi;
    @MockitoBean
    private OAuth2TokenCommonApi oauth2TokenApi;
    @MockitoBean
    private PasswordEncoder passwordEncoder;
    @MockitoBean
    private MemberUserProducer memberUserProducer;

    // ========== createPointRecord ==========

    @Test
    public void testCreatePointRecord_concurrentDecrNotEnough() throws Exception {
        // mock 資料
        MemberUserDO user = createUser(100);

        // 呼叫：兩筆併發各扣 80 積分
        List<Throwable> errors = concurrentCreatePointRecord(user.getId(), -80);
        // 斷言：兩筆都透過了預檢查，但只有一筆扣減成功
        verify(memberUserService, times(2)).updateUserPoint(eq(user.getId()), eq(-80));
        assertEquals(1, errors.size());
        assertServiceException(() -> {
            throw errors.get(0);
        }, USER_POINT_NOT_ENOUGH);
        assertEquals(20, memberUserMapper.selectById(user.getId()).getPoint());
        // 斷言：失敗的一筆整體回滾，只有成功的一筆流水
        List<MemberPointRecordDO> records = getPointRecordList(user.getId());
        assertEquals(1, records.size());
        assertEquals(-80, records.get(0).getPoint());
        assertEquals(20, records.get(0).getTotalPoint());
    }

    @Test
    public void testCreatePointRecord_concurrentDecr() throws Exception {
        // mock 資料
        MemberUserDO user = createUser(100);

        // 呼叫：兩筆併發各扣 40 積分
        List<Throwable> errors = concurrentCreatePointRecord(user.getId(), -40);
        // 斷言：流水按實際扣減先後記錄變動後的積分
        assertEquals(0, errors.size());
        assertEquals(20, memberUserMapper.selectById(user.getId()).getPoint());
        List<MemberPointRecordDO> records = getPointRecordList(user.getId());
        assertEquals(Arrays.asList(-40, -40), convertList(records, MemberPointRecordDO::getPoint));
        assertEquals(Arrays.asList(60, 20), convertList(records, MemberPointRecordDO::getTotalPoint));
    }

    @Test
    public void testCreatePointRecord_concurrentIncr() throws Exception {
        // mock 資料
        MemberUserDO user = createUser(100);

        // 呼叫：兩筆併發各加 40 積分
        List<Throwable> errors = concurrentCreatePointRecord(user.getId(), 40);
        // 斷言：流水按實際增加先後記錄變動後的積分
        assertEquals(0, errors.size());
        assertEquals(180, memberUserMapper.selectById(user.getId()).getPoint());
        List<MemberPointRecordDO> records = getPointRecordList(user.getId());
        assertEquals(Arrays.asList(40, 40), convertList(records, MemberPointRecordDO::getPoint));
        assertEquals(Arrays.asList(140, 180), convertList(records, MemberPointRecordDO::getTotalPoint));
    }

    @Test
    public void testCreatePointRecord_notEnough() {
        // mock 資料
        MemberUserDO user = createUser(20);

        // 呼叫：預檢查積分不足，列印日誌後直接返回
        memberPointRecordService.createPointRecord(user.getId(), -80, SIGN, randomString());
        // 斷言
        verify(memberUserService, never()).updateUserPoint(anyLong(), anyInt());
        assertEquals(20, memberUserMapper.selectById(user.getId()).getPoint());
        assertEquals(0, getPointRecordList(user.getId()).size());
    }

    @Test
    public void testCreatePointRecord_orderUseNotEnough() {
        // mock 資料：例如說，併發下單時，前一筆已扣減積分
        MemberUserDO user = createUser(20);

        // 呼叫，並斷言異常：下單抵扣積分不足，需丟擲異常，使訂單一起回滾
        assertServiceException(() -> memberPointRecordService.createPointRecord(user.getId(), -80, ORDER_USE,
                randomString()), USER_POINT_NOT_ENOUGH);
        // 斷言
        verify(memberUserService, never()).updateUserPoint(anyLong(), anyInt());
        assertEquals(20, memberUserMapper.selectById(user.getId()).getPoint());
        assertEquals(0, getPointRecordList(user.getId()).size());
    }

    @Test
    public void testCreatePointRecord_orderGiveCancelNotEnough() {
        // mock 資料：贈送的積分，已經被使用
        MemberUserDO user = createUser(20);

        // 呼叫：取消訂單扣除贈送積分時，積分不足，保持列印日誌後直接返回，不阻塞取消訂單
        memberPointRecordService.createPointRecord(user.getId(), -80, ORDER_GIVE_CANCEL, randomString());
        // 斷言
        verify(memberUserService, never()).updateUserPoint(anyLong(), anyInt());
        assertEquals(20, memberUserMapper.selectById(user.getId()).getPoint());
        assertEquals(0, getPointRecordList(user.getId()).size());
    }

    @Test
    public void testCreatePointRecord_orderUseSuccess() {
        // mock 資料
        MemberUserDO user = createUser(100);

        // 呼叫：下單抵扣積分，積分充足
        memberPointRecordService.createPointRecord(user.getId(), -100, ORDER_USE, randomString());
        // 斷言
        assertEquals(0, memberUserMapper.selectById(user.getId()).getPoint());
        List<MemberPointRecordDO> records = getPointRecordList(user.getId());
        assertEquals(1, records.size());
        assertEquals(-100, records.get(0).getPoint());
        assertEquals(0, records.get(0).getTotalPoint());
    }

    @Test
    public void testCreatePointRecord_sameSqlSession() {
        // mock 資料
        MemberUserDO user = createUser(100);

        // 呼叫：同一事務（SqlSession）內，先查詢，再變動積分，再查詢
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            MemberUserDO cachedUser = memberUserMapper.selectById(user.getId());
            assertSame(cachedUser, memberUserMapper.selectById(user.getId())); // 命中一級快取
            assertEquals(100, cachedUser.getPoint());

            memberPointRecordService.createPointRecord(user.getId(), -30, SIGN, randomString());

            // 斷言：UPDATE 清空了一級快取，查詢到自身寫入的積分
            MemberUserDO latestUser = memberUserMapper.selectById(user.getId());
            assertNotSame(cachedUser, latestUser);
            assertEquals(70, latestUser.getPoint());
        });
        // 斷言：流水使用 UPDATE 後重新讀取的積分
        verify(memberUserService, times(2)).getUser(eq(user.getId()));
        List<MemberPointRecordDO> records = getPointRecordList(user.getId());
        assertEquals(1, records.size());
        assertEquals(70, records.get(0).getTotalPoint());
        assertEquals(70, memberUserMapper.selectById(user.getId()).getPoint());
    }

    @Test
    public void testCreatePointRecord_insertFailRollback() {
        // mock 資料
        MemberUserDO user = createUser(100);
        // mock 方法：記錄每次讀取到的積分
        List<Integer> readPoints = new CopyOnWriteArrayList<>();
        doAnswer(invocation -> {
            MemberUserDO result = (MemberUserDO) invocation.callRealMethod();
            readPoints.add(result.getPoint());
            return result;
        }).when(memberUserService).getUser(eq(user.getId()));

        // 呼叫：bizId 為空，違反 biz_id 非空約束，插入流水失敗
        assertThrows(DataIntegrityViolationException.class,
                () -> memberPointRecordService.createPointRecord(user.getId(), -30, SIGN, null));
        // 斷言：事務內積分已扣減為 70，隨插入流水失敗一起回滾
        assertEquals(Arrays.asList(100, 70), readPoints);
        assertEquals(100, memberUserMapper.selectById(user.getId()).getPoint());
        assertEquals(0, getPointRecordList(user.getId()).size());
    }

    // ========== getPointRecordPage ==========

    @Test
    public void testGetPointRecordPage_app() {
        // mock 資料（目前使用者：一條增加、一條減少；另一個使用者：一條增加）
        MemberUserDO user = createUser(100);
        MemberUserDO otherUser = createUser(100);
        MemberPointRecordDO addRecord = insertPointRecord(user.getId(), 10);
        MemberPointRecordDO reduceRecord = insertPointRecord(user.getId(), -5);
        insertPointRecord(otherUser.getId(), 7);

        // 呼叫：不篩選增減
        PageResult<MemberPointRecordDO> pageResult = memberPointRecordService.getPointRecordPage(user.getId(),
                new AppMemberPointRecordPageReqVO());
        // 斷言：只有目前使用者的記錄，按編號倒序
        assertEquals(2, pageResult.getTotal());
        assertEquals(Arrays.asList(reduceRecord.getId(), addRecord.getId()),
                convertList(pageResult.getList(), MemberPointRecordDO::getId));

        // 呼叫：只看增加
        pageResult = memberPointRecordService.getPointRecordPage(user.getId(),
                new AppMemberPointRecordPageReqVO().setAddStatus(true));
        // 斷言
        assertEquals(Collections.singletonList(addRecord.getId()),
                convertList(pageResult.getList(), MemberPointRecordDO::getId));

        // 呼叫：只看減少
        pageResult = memberPointRecordService.getPointRecordPage(user.getId(),
                new AppMemberPointRecordPageReqVO().setAddStatus(false));
        // 斷言
        assertEquals(Collections.singletonList(reduceRecord.getId()),
                convertList(pageResult.getList(), MemberPointRecordDO::getId));
    }

    @Test
    public void testGetPointRecordPage_admin_nickname() {
        // mock 資料（兩個使用者各一條記錄）
        MemberUserDO user = createUser(100, "芋道原始碼");
        MemberUserDO otherUser = createUser(100, "土豆");
        MemberPointRecordDO record = insertPointRecord(user.getId(), 10);
        insertPointRecord(otherUser.getId(), 7);

        // 呼叫：暱稱模糊匹配到一個使用者
        PageResult<MemberPointRecordDO> pageResult = memberPointRecordService.getPointRecordPage(
                new MemberPointRecordPageReqVO().setNickname("芋道"));
        // 斷言：只有這個使用者的記錄
        assertEquals(1, pageResult.getTotal());
        assertEquals(record.getId(), pageResult.getList().get(0).getId());

        // 呼叫：暱稱沒有匹配的使用者
        pageResult = memberPointRecordService.getPointRecordPage(
                new MemberPointRecordPageReqVO().setNickname("不存在"));
        // 斷言：返回空分頁
        assertEquals(0, pageResult.getTotal());
        assertTrue(pageResult.getList().isEmpty());
    }

    @Test
    public void testGetPointRecordPage_admin_createTime() {
        // mock 資料（範圍內、範圍外各一條記錄）
        MemberUserDO user = createUser(100);
        MemberPointRecordDO record = insertPointRecord(user.getId(), 10, buildTime(2020, 12, 12));
        insertPointRecord(user.getId(), 7, buildTime(2020, 11, 11));

        // 呼叫
        PageResult<MemberPointRecordDO> pageResult = memberPointRecordService.getPointRecordPage(
                new MemberPointRecordPageReqVO().setCreateTime(buildBetweenTime(2020, 12, 1, 2020, 12, 24)));
        // 斷言：只有建立時間在範圍內的記錄
        assertEquals(1, pageResult.getTotal());
        assertEquals(record.getId(), pageResult.getList().get(0).getId());
    }

    // ========== 私有方法 ==========

    /**
     * 兩個執行緒各自開啟事務，都讀取到變動前的積分後，再併發變動積分
     *
     * @return 失敗執行緒的異常
     */
    private List<Throwable> concurrentCreatePointRecord(Long userId, Integer point) throws Exception {
        // 首次讀取積分後，等待另一個執行緒也讀取完成；UPDATE 後的重新讀取不再等待
        CountDownLatch latch = new CountDownLatch(2);
        doAnswer(invocation -> {
            Object result = invocation.callRealMethod();
            latch.countDown();
            assertTrue(latch.await(10, TimeUnit.SECONDS));
            return result;
        }).when(memberUserService).getUser(eq(userId));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                futures.add(executor.submit(() -> memberPointRecordService.createPointRecord(
                        userId, point, SIGN, randomString())));
            }
            List<Throwable> errors = new ArrayList<>();
            for (Future<?> future : futures) {
                try {
                    future.get(30, TimeUnit.SECONDS);
                } catch (ExecutionException ex) {
                    errors.add(ex.getCause());
                }
            }
            return errors;
        } finally {
            executor.shutdownNow();
        }
    }

    private MemberUserDO createUser(Integer point) {
        MemberUserDO user = MemberUserDO.builder().mobile("15601691300").status(CommonStatusEnum.ENABLE.getStatus())
                .registerIp("127.0.0.1").point(point).build();
        memberUserMapper.insert(user);
        return user;
    }

    private MemberUserDO createUser(Integer point, String nickname) {
        MemberUserDO user = MemberUserDO.builder().mobile("15601691300").status(CommonStatusEnum.ENABLE.getStatus())
                .registerIp("127.0.0.1").point(point).nickname(nickname).build();
        memberUserMapper.insert(user);
        return user;
    }

    private MemberPointRecordDO insertPointRecord(Long userId, Integer point) {
        MemberPointRecordDO record = new MemberPointRecordDO().setUserId(userId).setBizId(randomString())
                .setBizType(SIGN.getType()).setTitle(SIGN.getName()).setPoint(point).setTotalPoint(100);
        memberPointRecordMapper.insert(record);
        return record;
    }

    private MemberPointRecordDO insertPointRecord(Long userId, Integer point, LocalDateTime createTime) {
        MemberPointRecordDO record = new MemberPointRecordDO().setUserId(userId).setBizId(randomString())
                .setBizType(SIGN.getType()).setTitle(SIGN.getName()).setPoint(point).setTotalPoint(100);
        record.setCreateTime(createTime);
        memberPointRecordMapper.insert(record);
        return record;
    }

    private List<MemberPointRecordDO> getPointRecordList(Long userId) {
        return memberPointRecordMapper.selectList(new LambdaQueryWrapperX<MemberPointRecordDO>()
                .eq(MemberPointRecordDO::getUserId, userId)
                .orderByAsc(MemberPointRecordDO::getId));
    }

}
