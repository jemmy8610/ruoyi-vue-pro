package cn.iocoder.yudao.module.member.service.signin;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.member.controller.admin.signin.vo.record.MemberSignInRecordPageReqVO;
import cn.iocoder.yudao.module.member.controller.app.signin.vo.record.AppMemberSignInRecordSummaryRespVO;
import cn.iocoder.yudao.module.member.dal.dataobject.signin.MemberSignInConfigDO;
import cn.iocoder.yudao.module.member.dal.dataobject.signin.MemberSignInRecordDO;
import cn.iocoder.yudao.module.member.dal.dataobject.user.MemberUserDO;
import cn.iocoder.yudao.module.member.dal.mysql.signin.MemberSignInConfigMapper;
import cn.iocoder.yudao.module.member.dal.mysql.signin.MemberSignInRecordMapper;
import cn.iocoder.yudao.module.member.enums.MemberExperienceBizTypeEnum;
import cn.iocoder.yudao.module.member.enums.point.MemberPointBizTypeEnum;
import cn.iocoder.yudao.module.member.service.level.MemberLevelService;
import cn.iocoder.yudao.module.member.service.point.MemberPointRecordService;
import cn.iocoder.yudao.module.member.service.user.MemberUserService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;

import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.member.enums.ErrorCodeConstants.SIGN_IN_RECORD_TODAY_EXISTS;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link MemberSignInRecordServiceImpl} 的單元測試類
 *
 * 簽到記錄、簽到規則走真實的 Mapper 和 H2；積分、經驗、會員三個 Service 是 Mock，只核對交給它們的入參
 *
 * @author 芋道原始碼
 */
@Import({MemberSignInRecordServiceImpl.class, MemberSignInConfigServiceImpl.class})
public class MemberSignInRecordServiceImplTest extends BaseDbUnitTest {

    private static final Long USER_ID = 1L;
    private static final Long OTHER_USER_ID = 2L;

    @Resource
    private MemberSignInRecordServiceImpl signInRecordService;

    @Resource
    private MemberSignInRecordMapper signInRecordMapper;
    @Resource
    private MemberSignInConfigMapper signInConfigMapper;

    @MockitoBean
    private MemberPointRecordService pointRecordService;
    @MockitoBean
    private MemberLevelService memberLevelService;
    @MockitoBean
    private MemberUserService memberUserService;

    // ========== createSignInRecord ==========

    @Test
    public void testCreateSignInRecord_firstDay() {
        // mock 資料（簽到規則：故意亂序插入，獎勵按天數匹配）
        insertConfig(2, 20, 2, CommonStatusEnum.ENABLE.getStatus());
        insertConfig(1, 10, 1, CommonStatusEnum.ENABLE.getStatus());
        insertConfig(3, 30, 3, CommonStatusEnum.ENABLE.getStatus());
        // mock 資料（另一個使用者今天已經簽到，不影響目前使用者）
        insertRecord(OTHER_USER_ID, 2, LocalDateTime.now());

        // 呼叫
        MemberSignInRecordDO record = signInRecordService.createSignInRecord(USER_ID);
        // 斷言：第 1 天，按第 1 天的規則獎勵，並且已經落庫
        assertSignInRecord(record, 1, 10, 1);
        assertSignInRecord(signInRecordMapper.selectById(record.getId()), 1, 10, 1);
        // 斷言：發放積分和經驗，業務編號是簽到記錄的編號
        verify(pointRecordService).createPointRecord(eq(USER_ID), eq(10),
                eq(MemberPointBizTypeEnum.SIGN), eq(String.valueOf(record.getId())));
        verify(memberLevelService).addExperience(eq(USER_ID), eq(1),
                eq(MemberExperienceBizTypeEnum.SIGN_IN), eq(String.valueOf(record.getId())));
    }

    @Test
    public void testCreateSignInRecord_continuous() {
        // mock 資料（簽到規則）
        insertEnableConfigs();
        // mock 資料（昨天簽到是第 1 天；更早的一條後插入、編號更大，用來區分「按時間取最近一條」）
        insertRecord(USER_ID, 1, LocalDateTime.now().minusDays(1));
        insertRecord(USER_ID, 3, LocalDateTime.now().minusDays(5));

        // 呼叫
        MemberSignInRecordDO record = signInRecordService.createSignInRecord(USER_ID);
        // 斷言：接著昨天，第 2 天
        assertSignInRecord(signInRecordMapper.selectById(record.getId()), 2, 20, 2);
        verify(pointRecordService).createPointRecord(eq(USER_ID), eq(20),
                eq(MemberPointBizTypeEnum.SIGN), eq(String.valueOf(record.getId())));
        verify(memberLevelService).addExperience(eq(USER_ID), eq(2),
                eq(MemberExperienceBizTypeEnum.SIGN_IN), eq(String.valueOf(record.getId())));
    }

    @Test
    public void testCreateSignInRecord_notContinuous() {
        // mock 資料（簽到規則）
        insertEnableConfigs();
        // mock 資料（前天簽到是第 2 天，昨天沒有簽到）
        insertRecord(USER_ID, 2, LocalDateTime.now().minusDays(2));

        // 呼叫
        MemberSignInRecordDO record = signInRecordService.createSignInRecord(USER_ID);
        // 斷言：斷籤後，重新從第 1 天開始
        assertSignInRecord(signInRecordMapper.selectById(record.getId()), 1, 10, 1);
    }

    @Test
    public void testCreateSignInRecord_exceedMaxDay() {
        // mock 資料（開啟的規則最大到第 3 天；第 4 天的規則已關閉，不參與計算）
        insertEnableConfigs();
        insertConfig(4, 40, 4, CommonStatusEnum.DISABLE.getStatus());
        // mock 資料（昨天簽到，已經是第 3 天）
        insertRecord(USER_ID, 3, LocalDateTime.now().minusDays(1));

        // 呼叫
        MemberSignInRecordDO record = signInRecordService.createSignInRecord(USER_ID);
        // 斷言：超過開啟規則的最大天數，開啟下一輪，回到第 1 天
        assertSignInRecord(signInRecordMapper.selectById(record.getId()), 1, 10, 1);
    }

    @Test
    public void testCreateSignInRecord_dayWithoutConfig() {
        // mock 資料（簽到規則：沒有第 2 天）
        insertConfig(1, 10, 1, CommonStatusEnum.ENABLE.getStatus());
        insertConfig(3, 30, 3, CommonStatusEnum.ENABLE.getStatus());
        // mock 資料（昨天簽到是第 1 天）
        insertRecord(USER_ID, 1, LocalDateTime.now().minusDays(1));

        // 呼叫
        MemberSignInRecordDO record = signInRecordService.createSignInRecord(USER_ID);
        // 斷言：第 2 天沒有規則，照常簽到，但不獎勵積分和經驗
        assertSignInRecord(signInRecordMapper.selectById(record.getId()), 2, 0, 0);
        verifyNoInteractions(pointRecordService, memberLevelService);
    }

    @Test
    public void testCreateSignInRecord_onlyPoint() {
        // mock 資料（簽到規則：只獎勵積分）
        insertConfig(1, 10, 0, CommonStatusEnum.ENABLE.getStatus());

        // 呼叫
        MemberSignInRecordDO record = signInRecordService.createSignInRecord(USER_ID);
        // 斷言：只增加積分，不增加經驗
        assertSignInRecord(signInRecordMapper.selectById(record.getId()), 1, 10, 0);
        verify(pointRecordService).createPointRecord(eq(USER_ID), eq(10),
                eq(MemberPointBizTypeEnum.SIGN), eq(String.valueOf(record.getId())));
        verifyNoInteractions(memberLevelService);
    }

    @Test
    public void testCreateSignInRecord_todayExists() {
        // mock 資料（簽到規則）
        insertEnableConfigs();
        // mock 資料（今天已經簽到）
        insertRecord(USER_ID, 1, LocalDateTime.now());

        // 呼叫，並斷言異常
        assertServiceException(() -> signInRecordService.createSignInRecord(USER_ID), SIGN_IN_RECORD_TODAY_EXISTS);
        // 斷言：沒有新增簽到記錄，也沒有發放獎勵
        assertEquals(1, signInRecordMapper.selectCount());
        verifyNoInteractions(pointRecordService, memberLevelService);
    }

    // ========== getSignInRecordSummary ==========

    @Test
    public void testGetSignInRecordSummary_neverSignIn() {
        // mock 資料（只有另一個使用者簽到過）
        insertRecord(OTHER_USER_ID, 3, LocalDateTime.now());

        // 呼叫
        AppMemberSignInRecordSummaryRespVO summary = signInRecordService.getSignInRecordSummary(USER_ID);
        // 斷言
        assertSummary(summary, 0, 0, false);
    }

    @Test
    public void testGetSignInRecordSummary_todaySignIn() {
        // mock 資料（目前使用者累計 3 天，今天簽到是第 2 天）
        insertRecord(USER_ID, 4, LocalDateTime.now().minusDays(5));
        insertRecord(USER_ID, 1, LocalDateTime.now().minusDays(1));
        insertRecord(USER_ID, 2, LocalDateTime.now());
        // mock 資料（另一個使用者的記錄不計入）
        insertRecord(OTHER_USER_ID, 7, LocalDateTime.now());

        // 呼叫
        AppMemberSignInRecordSummaryRespVO summary = signInRecordService.getSignInRecordSummary(USER_ID);
        // 斷言
        assertSummary(summary, 3, 2, true);
    }

    @Test
    public void testGetSignInRecordSummary_yesterdaySignIn() {
        // mock 資料（目前使用者累計 2 天，昨天簽到是第 2 天，今天還沒有簽到）
        insertRecord(USER_ID, 1, LocalDateTime.now().minusDays(2));
        insertRecord(USER_ID, 2, LocalDateTime.now().minusDays(1));

        // 呼叫
        AppMemberSignInRecordSummaryRespVO summary = signInRecordService.getSignInRecordSummary(USER_ID);
        // 斷言：連續簽到還沒有中斷
        assertSummary(summary, 2, 2, false);
    }

    @Test
    public void testGetSignInRecordSummary_notContinuous() {
        // mock 資料（目前使用者累計 1 天，最近一次是前天）
        insertRecord(USER_ID, 4, LocalDateTime.now().minusDays(2));

        // 呼叫
        AppMemberSignInRecordSummaryRespVO summary = signInRecordService.getSignInRecordSummary(USER_ID);
        // 斷言：已經斷籤，連續天數歸零
        assertSummary(summary, 1, 0, false);
    }

    // ========== getSignInRecordPage ==========

    @Test
    public void testGetSignInRecordPage_app() {
        // mock 資料（目前使用者兩條，另一個使用者一條）
        MemberSignInRecordDO record1 = insertRecord(USER_ID, 1, LocalDateTime.now().minusDays(1));
        MemberSignInRecordDO record2 = insertRecord(USER_ID, 2, LocalDateTime.now());
        insertRecord(OTHER_USER_ID, 1, LocalDateTime.now());

        // 呼叫
        PageResult<MemberSignInRecordDO> pageResult = signInRecordService.getSignInRecordPage(USER_ID, new PageParam());
        // 斷言：只有目前使用者的記錄，按編號倒序
        assertEquals(2, pageResult.getTotal());
        assertEquals(Arrays.asList(record2.getId(), record1.getId()),
                convertList(pageResult.getList(), MemberSignInRecordDO::getId));
    }

    @Test
    public void testGetSignInRecordPage_admin_nickname() {
        // mock 資料（三個使用者各一條）
        MemberSignInRecordDO record1 = insertRecord(USER_ID, 1, LocalDateTime.now());
        MemberSignInRecordDO record2 = insertRecord(OTHER_USER_ID, 2, LocalDateTime.now());
        insertRecord(3L, 3, LocalDateTime.now());
        // 準備引數
        MemberSignInRecordPageReqVO reqVO = new MemberSignInRecordPageReqVO().setNickname("芋道");
        // mock 方法（暱稱匹配到前兩個使用者）
        when(memberUserService.getUserListByNickname(eq("芋道"))).thenReturn(Arrays.asList(
                new MemberUserDO().setId(USER_ID), new MemberUserDO().setId(OTHER_USER_ID)));

        // 呼叫
        PageResult<MemberSignInRecordDO> pageResult = signInRecordService.getSignInRecordPage(reqVO);
        // 斷言：只有這兩個使用者的記錄，按編號倒序
        assertEquals(2, pageResult.getTotal());
        assertEquals(Arrays.asList(record2.getId(), record1.getId()),
                convertList(pageResult.getList(), MemberSignInRecordDO::getId));
    }

    @Test
    public void testGetSignInRecordPage_admin_nicknameNotFound() {
        // mock 資料
        insertRecord(USER_ID, 1, LocalDateTime.now());
        // 準備引數
        MemberSignInRecordPageReqVO reqVO = new MemberSignInRecordPageReqVO().setNickname("芋道");
        // mock 方法（暱稱沒有匹配的使用者）
        when(memberUserService.getUserListByNickname(eq("芋道"))).thenReturn(Collections.<MemberUserDO>emptyList());

        // 呼叫
        PageResult<MemberSignInRecordDO> pageResult = signInRecordService.getSignInRecordPage(reqVO);
        // 斷言：返回空分頁，而不是不帶使用者條件的全部記錄
        assertEquals(0, pageResult.getTotal());
        assertTrue(pageResult.getList().isEmpty());
    }

    // ========== 私有方法 ==========

    /**
     * 插入開啟的第 1、2、3 天的簽到規則，獎勵依次是 10 / 20 / 30 積分、1 / 2 / 3 經驗
     */
    private void insertEnableConfigs() {
        insertConfig(1, 10, 1, CommonStatusEnum.ENABLE.getStatus());
        insertConfig(2, 20, 2, CommonStatusEnum.ENABLE.getStatus());
        insertConfig(3, 30, 3, CommonStatusEnum.ENABLE.getStatus());
    }

    private void insertConfig(Integer day, Integer point, Integer experience, Integer status) {
        signInConfigMapper.insert(new MemberSignInConfigDO().setDay(day).setPoint(point).setExperience(experience)
                .setStatus(status));
    }

    private MemberSignInRecordDO insertRecord(Long userId, Integer day, LocalDateTime createTime) {
        MemberSignInRecordDO record = new MemberSignInRecordDO().setUserId(userId).setDay(day)
                .setPoint(0).setExperience(0);
        record.setCreateTime(createTime);
        signInRecordMapper.insert(record);
        return record;
    }

    private static void assertSignInRecord(MemberSignInRecordDO record, Integer day, Integer point, Integer experience) {
        assertEquals(USER_ID, record.getUserId());
        assertEquals(day, record.getDay());
        assertEquals(point, record.getPoint());
        assertEquals(experience, record.getExperience());
    }

    private static void assertSummary(AppMemberSignInRecordSummaryRespVO summary,
                                      Integer totalDay, Integer continuousDay, Boolean todaySignIn) {
        assertEquals(totalDay, summary.getTotalDay());
        assertEquals(continuousDay, summary.getContinuousDay());
        assertEquals(todaySignIn, summary.getTodaySignIn());
    }

}
