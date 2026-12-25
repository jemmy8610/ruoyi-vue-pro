package cn.iocoder.yudao.module.member.service.level;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.util.collection.ArrayUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.member.controller.admin.level.vo.level.MemberLevelCreateReqVO;
import cn.iocoder.yudao.module.member.controller.admin.level.vo.level.MemberLevelListReqVO;
import cn.iocoder.yudao.module.member.controller.admin.level.vo.level.MemberLevelUpdateReqVO;
import cn.iocoder.yudao.module.member.controller.admin.user.vo.MemberUserUpdateLevelReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.level.MemberLevelDO;
import cn.iocoder.yudao.module.member.dal.dataobject.level.MemberLevelRecordDO;
import cn.iocoder.yudao.module.member.dal.dataobject.user.MemberUserDO;
import cn.iocoder.yudao.module.member.dal.mysql.level.MemberLevelMapper;
import cn.iocoder.yudao.module.member.enums.MemberExperienceBizTypeEnum;
import cn.iocoder.yudao.module.member.service.user.MemberUserService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.function.Consumer;

import static cn.hutool.core.util.RandomUtil.randomInt;
import static cn.iocoder.yudao.framework.common.util.object.ObjectUtils.cloneIgnoreId;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.*;
import static cn.iocoder.yudao.module.member.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// TODO 芋艿：完全 review 完，在去 review 單測
/**
 * {@link MemberLevelServiceImpl} 的單元測試類
 *
 * @author owen
 */
@Import(MemberLevelServiceImpl.class)
public class MemberLevelServiceImplTest extends BaseDbUnitTest {

    @Resource
    private MemberLevelServiceImpl levelService;

    @Resource
    private MemberLevelMapper memberlevelMapper;

    @MockitoBean
    private MemberLevelRecordService memberLevelRecordService;
    @MockitoBean
    private MemberExperienceRecordService memberExperienceRecordService;
    @MockitoBean
    private MemberUserService memberUserService;

    @Test
    public void testCreateLevel_success() {
        // 準備引數
        MemberLevelCreateReqVO reqVO = randomPojo(MemberLevelCreateReqVO.class, o -> {
            o.setDiscountPercent(randomInt());
            o.setIcon(randomURL());
            o.setBackgroundUrl(randomURL());
            o.setStatus(randomCommonStatus());
        });

        // 呼叫
        Long levelId = levelService.createLevel(reqVO);
        // 斷言
        assertNotNull(levelId);
        MemberLevelDO level = memberlevelMapper.selectById(levelId);
        assertPojoEquals(reqVO, level);
    }

    @Test
    public void testUpdateLevel_success() {
        // mock 資料
        MemberLevelDO dbLevel = randomPojo(MemberLevelDO.class);
        memberlevelMapper.insert(dbLevel);// @Sql: 先插入出一條存在的資料
        // 準備引數
        MemberLevelUpdateReqVO reqVO = randomPojo(MemberLevelUpdateReqVO.class, o -> {
            o.setId(dbLevel.getId()); // 設定更新的 ID
            // 以下要保持一致
            o.setName(dbLevel.getName());
            o.setLevel(dbLevel.getLevel());
            o.setExperience(dbLevel.getExperience());
            // 以下是要修改的欄位
            o.setDiscountPercent(randomInt());
            o.setIcon(randomURL());
            o.setBackgroundUrl(randomURL());
            o.setStatus(randomCommonStatus());
        });

        // 呼叫
        levelService.updateLevel(reqVO);
        // 斷言
        MemberLevelDO level = memberlevelMapper.selectById(reqVO.getId()); // 取得最新的
        assertPojoEquals(reqVO, level);
    }

    @Test
    public void testUpdateLevel_notExists() {
        // 準備引數
        MemberLevelUpdateReqVO reqVO = randomPojo(MemberLevelUpdateReqVO.class);

        // 呼叫，並斷言異常
        assertServiceException(() -> levelService.updateLevel(reqVO), LEVEL_NOT_EXISTS);
    }

    @Test
    public void testDeleteLevel_success() {
        // mock 資料
        MemberLevelDO dbLevel = randomPojo(MemberLevelDO.class);
        memberlevelMapper.insert(dbLevel);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbLevel.getId();

        // 呼叫
        levelService.deleteLevel(id);
        // 斷言：資料已經被刪除
        assertNull(memberlevelMapper.selectById(id));
    }

    @Test
    public void testDeleteLevel_notExists() {
        // 準備引數
        Long id = randomLongId();

        // 呼叫，並斷言異常
        assertServiceException(() -> levelService.deleteLevel(id), LEVEL_NOT_EXISTS);
    }

    @Test
    public void testGetLevelList() {
        // mock 資料
        MemberLevelDO dbLevel = randomPojo(MemberLevelDO.class, o -> { // 等會查詢到
            o.setName("黃金會員");
            o.setStatus(1);
        });
        memberlevelMapper.insert(dbLevel);
        // 測試 name 不匹配
        memberlevelMapper.insert(cloneIgnoreId(dbLevel, o -> o.setName("")));
        // 測試 status 不匹配
        memberlevelMapper.insert(cloneIgnoreId(dbLevel, o -> o.setStatus(0)));
        // 準備引數
        MemberLevelListReqVO reqVO = new MemberLevelListReqVO();
        reqVO.setName("黃金會員");
        reqVO.setStatus(1);

        // 呼叫
        List<MemberLevelDO> list = levelService.getLevelList(reqVO);
        // 斷言
        assertEquals(1, list.size());
        assertPojoEquals(dbLevel, list.get(0));
    }

    @Test
    public void testCreateLevel_nameUnique() {
        // 準備引數
        String name = randomString();
        // mock 資料
        memberlevelMapper.insert(randomLevelDO(o -> o.setName(name)));
        List<MemberLevelDO> list = memberlevelMapper.selectList();

        // 呼叫，並斷言異常
        assertServiceException(() -> levelService.validateNameUnique(list, null, name), LEVEL_NAME_EXISTS, name);
    }

    @Test
    public void testUpdateLevel_nameUnique() {
        // 準備引數
        Long id = randomLongId();
        String name = randomString();
        // mock 資料
        memberlevelMapper.insert(randomLevelDO(o -> o.setName(name)));
        List<MemberLevelDO> list = memberlevelMapper.selectList();

        // 呼叫，並斷言異常
        assertServiceException(() -> levelService.validateNameUnique(list, id, name), LEVEL_NAME_EXISTS, name);
    }

    @Test
    public void testCreateLevel_levelUnique() {
        // 準備引數
        Integer level = randomInteger();
        String name = randomString();
        // mock 資料
        memberlevelMapper.insert(randomLevelDO(o -> {
            o.setLevel(level);
            o.setName(name);
        }));
        List<MemberLevelDO> list = memberlevelMapper.selectList();

        // 呼叫，並斷言異常
        assertServiceException(() -> levelService.validateLevelUnique(list, null, level), LEVEL_VALUE_EXISTS, level, name);
    }

    @Test
    public void testUpdateLevel_levelUnique() {
        // 準備引數
        Long id = randomLongId();
        Integer level = randomInteger();
        String name = randomString();
        // mock 資料
        memberlevelMapper.insert(randomLevelDO(o -> {
            o.setLevel(level);
            o.setName(name);
        }));
        List<MemberLevelDO> list = memberlevelMapper.selectList();

        // 呼叫，並斷言異常
        assertServiceException(() -> levelService.validateLevelUnique(list, id, level), LEVEL_VALUE_EXISTS, level, name);
    }

    @Test
    public void testCreateLevel_experienceOutRange() {
        // 準備引數
        int level = 10;
        int experience = 10;
        String name = randomString();
        // mock 資料
        memberlevelMapper.insert(randomLevelDO(o -> {
            o.setLevel(level);
            o.setExperience(experience);
            o.setName(name);
        }));
        List<MemberLevelDO> list = memberlevelMapper.selectList();

        // 呼叫，並斷言異常
        assertServiceException(() -> levelService.validateExperienceOutRange(list, null, level + 1, experience - 1), LEVEL_EXPERIENCE_MIN, name, level);
        // 呼叫，並斷言異常
        assertServiceException(() -> levelService.validateExperienceOutRange(list, null, level - 1, experience + 1), LEVEL_EXPERIENCE_MAX, name, level);
    }

    @Test
    public void testUpdateLevel_experienceOutRange() {
        // 準備引數
        int level = 10;
        int experience = 10;
        Long id = randomLongId();
        String name = randomString();
        // mock 資料
        memberlevelMapper.insert(randomLevelDO(o -> {
            o.setLevel(level);
            o.setExperience(experience);
            o.setName(name);
        }));
        List<MemberLevelDO> list = memberlevelMapper.selectList();

        // 呼叫，並斷言異常
        assertServiceException(() -> levelService.validateExperienceOutRange(list, id, level + 1, experience - 1), LEVEL_EXPERIENCE_MIN, name, level);
        // 呼叫，並斷言異常
        assertServiceException(() -> levelService.validateExperienceOutRange(list, id, level - 1, experience + 1), LEVEL_EXPERIENCE_MAX, name, level);
    }

    @Test
    public void testDeleteLevel_hasUser() {
        // mock 資料
        MemberLevelDO dbLevel = randomLevelDO();
        memberlevelMapper.insert(dbLevel);
        // 準備引數
        Long id = dbLevel.getId();
        // mock 方法（等級下有使用者）
        when(memberUserService.getUserCountByLevelId(eq(id))).thenReturn(1L);

        // 呼叫，並斷言異常
        assertServiceException(() -> levelService.deleteLevel(id), LEVEL_HAS_USER);
        // 斷言：等級沒有被刪除
        assertNotNull(memberlevelMapper.selectById(id));
    }

    // ========== addExperience ==========

    @Test
    public void testAddExperience_levelUp() {
        // mock 資料（等級：1 級 100 經驗、2 級 200 經驗，3 級 300 經驗但已關閉）
        insertLevel(1, 100, CommonStatusEnum.ENABLE.getStatus());
        MemberLevelDO level2 = insertLevel(2, 200, CommonStatusEnum.ENABLE.getStatus());
        insertLevel(3, 300, CommonStatusEnum.DISABLE.getStatus());
        // mock 方法（使用者：90 經驗，還沒有等級）
        MemberUserDO user = new MemberUserDO().setId(randomLongId()).setExperience(90);
        when(memberUserService.getUser(eq(user.getId()))).thenReturn(user);

        // 呼叫
        levelService.addExperience(user.getId(), 260, MemberExperienceBizTypeEnum.ORDER_GIVE, "1024");
        // 斷言：經驗記錄
        verify(memberExperienceRecordService).createExperienceRecord(eq(user.getId()), eq(260), eq(350),
                eq(MemberExperienceBizTypeEnum.ORDER_GIVE), eq("1024"));
        // 斷言：等級記錄。350 經驗夠得上 3 級，但 3 級已關閉，只升到 2 級
        verify(memberLevelRecordService).createLevelRecord(argThat((MemberLevelRecordDO record) ->
                record.getUserId().equals(user.getId()) && record.getLevelId().equals(level2.getId())
                        && record.getLevel().equals(2)
                        && record.getDiscountPercent().equals(level2.getDiscountPercent())
                        && record.getUserExperience().equals(350)));
        // 斷言：使用者的等級和經驗
        verify(memberUserService).updateUserLevel(eq(user.getId()), eq(level2.getId()), eq(350));
    }

    @Test
    public void testAddExperience_levelUnchanged() {
        // mock 資料
        MemberLevelDO level1 = insertLevel(1, 100, CommonStatusEnum.ENABLE.getStatus());
        insertLevel(2, 200, CommonStatusEnum.ENABLE.getStatus());
        // mock 方法（使用者：1 級，100 經驗）
        MemberUserDO user = new MemberUserDO().setId(randomLongId()).setLevelId(level1.getId()).setExperience(100);
        when(memberUserService.getUser(eq(user.getId()))).thenReturn(user);

        // 呼叫
        levelService.addExperience(user.getId(), 10, MemberExperienceBizTypeEnum.SIGN_IN, "1024");
        // 斷言：經驗增加，等級不變，不產生等級記錄
        verify(memberExperienceRecordService).createExperienceRecord(eq(user.getId()), eq(10), eq(110),
                eq(MemberExperienceBizTypeEnum.SIGN_IN), eq("1024"));
        verify(memberLevelRecordService, never()).createLevelRecord(any());
        verify(memberUserService).updateUserLevel(eq(user.getId()), eq(level1.getId()), eq(110));
    }

    @Test
    public void testAddExperience_reduce() {
        // mock 資料
        insertLevel(1, 100, CommonStatusEnum.ENABLE.getStatus());
        // mock 方法（使用者：30 經驗，還沒有等級）
        MemberUserDO user = new MemberUserDO().setId(randomLongId()).setExperience(30);
        when(memberUserService.getUser(eq(user.getId()))).thenReturn(user);

        // 呼叫：扣減類的業務型別，傳入的是正數
        levelService.addExperience(user.getId(), 50, MemberExperienceBizTypeEnum.ORDER_GIVE_CANCEL, "1024");
        // 斷言：按負數記錄；經驗不夠扣時，最多扣到 0
        verify(memberExperienceRecordService).createExperienceRecord(eq(user.getId()), eq(-50), eq(0),
                eq(MemberExperienceBizTypeEnum.ORDER_GIVE_CANCEL), eq("1024"));
        verify(memberLevelRecordService, never()).createLevelRecord(any());
        verify(memberUserService).updateUserLevel(eq(user.getId()), isNull(), eq(0));
    }

    @Test
    public void testAddExperience_zero() {
        // 呼叫
        levelService.addExperience(randomLongId(), 0, MemberExperienceBizTypeEnum.SIGN_IN, "1024");
        // 斷言：經驗為 0 時不做任何處理
        verifyNoInteractions(memberUserService, memberExperienceRecordService, memberLevelRecordService);
    }

    // ========== updateUserLevel ==========

    @Test
    public void testUpdateUserLevel_success() {
        // mock 資料
        MemberLevelDO level = insertLevel(2, 200, CommonStatusEnum.ENABLE.getStatus());
        // mock 方法（使用者：90 經驗，還沒有等級）
        MemberUserDO user = new MemberUserDO().setId(randomLongId()).setExperience(90);
        when(memberUserService.getUser(eq(user.getId()))).thenReturn(user);
        // 準備引數
        MemberUserUpdateLevelReqVO reqVO = new MemberUserUpdateLevelReqVO().setId(user.getId())
                .setLevelId(level.getId()).setReason("推廣需要");

        // 呼叫
        levelService.updateUserLevel(reqVO);
        // 斷言：等級記錄
        verify(memberLevelRecordService).createLevelRecord(argThat((MemberLevelRecordDO record) ->
                record.getUserId().equals(user.getId()) && record.getLevelId().equals(level.getId())
                        && record.getLevel().equals(2) && record.getUserExperience().equals(200)
                        && "推廣需要".equals(record.getRemark())));
        // 斷言：經驗記錄。會員的經驗直接調整為該等級的升級經驗
        verify(memberExperienceRecordService).createExperienceRecord(eq(user.getId()), eq(110), eq(200),
                eq(MemberExperienceBizTypeEnum.ADMIN), anyString());
        // 斷言：使用者的等級和經驗
        verify(memberUserService).updateUserLevel(eq(user.getId()), eq(level.getId()), eq(200));
    }

    @Test
    public void testUpdateUserLevel_cancel() {
        // mock 資料
        MemberLevelDO level = insertLevel(2, 200, CommonStatusEnum.ENABLE.getStatus());
        // mock 方法（使用者：2 級，200 經驗）
        MemberUserDO user = new MemberUserDO().setId(randomLongId()).setLevelId(level.getId()).setExperience(200);
        when(memberUserService.getUser(eq(user.getId()))).thenReturn(user);
        // 準備引數（等級編號為空，表示取消等級）
        MemberUserUpdateLevelReqVO reqVO = new MemberUserUpdateLevelReqVO().setId(user.getId()).setReason("違規處理");

        // 呼叫
        levelService.updateUserLevel(reqVO);
        // 斷言：等級記錄不帶等級，會員經驗清零
        verify(memberLevelRecordService).createLevelRecord(argThat((MemberLevelRecordDO record) ->
                record.getUserId().equals(user.getId()) && record.getLevelId() == null
                        && record.getUserExperience().equals(0)));
        verify(memberExperienceRecordService).createExperienceRecord(eq(user.getId()), eq(-200), eq(0),
                eq(MemberExperienceBizTypeEnum.ADMIN), anyString());
        verify(memberUserService).updateUserLevel(eq(user.getId()), isNull(), eq(0));
    }

    @Test
    public void testUpdateUserLevel_unchanged() {
        // mock 資料
        MemberLevelDO level = insertLevel(2, 200, CommonStatusEnum.ENABLE.getStatus());
        // mock 方法（使用者已經是這個等級）
        MemberUserDO user = new MemberUserDO().setId(randomLongId()).setLevelId(level.getId()).setExperience(260);
        when(memberUserService.getUser(eq(user.getId()))).thenReturn(user);
        // 準備引數
        MemberUserUpdateLevelReqVO reqVO = new MemberUserUpdateLevelReqVO().setId(user.getId())
                .setLevelId(level.getId()).setReason("推廣需要");

        // 呼叫
        levelService.updateUserLevel(reqVO);
        // 斷言：等級沒有變化時，不產生記錄，也不改使用者
        verifyNoInteractions(memberLevelRecordService, memberExperienceRecordService);
        verify(memberUserService, never()).updateUserLevel(any(), any(), any());
    }

    @Test
    public void testUpdateUserLevel_userNotExists() {
        // 準備引數
        MemberUserUpdateLevelReqVO reqVO = new MemberUserUpdateLevelReqVO().setId(randomLongId())
                .setLevelId(randomLongId()).setReason("推廣需要");

        // 呼叫，並斷言異常
        assertServiceException(() -> levelService.updateUserLevel(reqVO), USER_NOT_EXISTS);
    }

    @Test
    public void testUpdateUserLevel_levelNotExists() {
        // mock 方法（使用者：90 經驗，還沒有等級）
        MemberUserDO user = new MemberUserDO().setId(randomLongId()).setExperience(90);
        when(memberUserService.getUser(eq(user.getId()))).thenReturn(user);
        // 準備引數（等級不存在）
        MemberUserUpdateLevelReqVO reqVO = new MemberUserUpdateLevelReqVO().setId(user.getId())
                .setLevelId(randomLongId()).setReason("推廣需要");

        // 呼叫，並斷言異常
        assertServiceException(() -> levelService.updateUserLevel(reqVO), LEVEL_NOT_EXISTS);
        // 斷言：不產生記錄，也不改使用者
        verifyNoInteractions(memberLevelRecordService, memberExperienceRecordService);
        verify(memberUserService, never()).updateUserLevel(any(), any(), any());
    }

    // ========== 隨機物件 ==========

    private MemberLevelDO insertLevel(Integer level, Integer experience, Integer status) {
        MemberLevelDO levelDO = randomLevelDO(o -> o.setLevel(level).setExperience(experience).setStatus(status));
        memberlevelMapper.insert(levelDO);
        return levelDO;
    }

    @SafeVarargs
    private static MemberLevelDO randomLevelDO(Consumer<MemberLevelDO>... consumers) {
        Consumer<MemberLevelDO> consumer = (o) -> {
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
            o.setDiscountPercent(randomInt(0, 100));
            o.setIcon(randomURL());
            o.setBackgroundUrl(randomURL());
        };
        return randomPojo(MemberLevelDO.class, ArrayUtils.append(consumer, consumers));
    }
}
