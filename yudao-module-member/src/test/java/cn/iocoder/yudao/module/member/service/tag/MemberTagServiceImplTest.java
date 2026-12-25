package cn.iocoder.yudao.module.member.service.tag;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.member.controller.admin.tag.vo.MemberTagCreateReqVO;
import cn.iocoder.yudao.module.member.controller.admin.tag.vo.MemberTagPageReqVO;
import cn.iocoder.yudao.module.member.controller.admin.tag.vo.MemberTagUpdateReqVO;
import cn.iocoder.yudao.module.member.dal.dataobject.tag.MemberTagDO;
import cn.iocoder.yudao.module.member.dal.mysql.tag.MemberTagMapper;
import cn.iocoder.yudao.module.member.service.user.MemberUserService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static cn.iocoder.yudao.framework.common.util.date.LocalDateTimeUtils.buildBetweenTime;
import static cn.iocoder.yudao.framework.common.util.date.LocalDateTimeUtils.buildTime;
import static cn.iocoder.yudao.framework.common.util.object.ObjectUtils.cloneIgnoreId;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomLongId;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomPojo;
import static cn.iocoder.yudao.module.member.enums.ErrorCodeConstants.TAG_HAS_USER;
import static cn.iocoder.yudao.module.member.enums.ErrorCodeConstants.TAG_NAME_EXISTS;
import static cn.iocoder.yudao.module.member.enums.ErrorCodeConstants.TAG_NOT_EXISTS;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

// TODO 芋艿：完全 review 完，在去 review 單測
/**
 * {@link MemberTagServiceImpl} 的單元測試類
 *
 * @author 芋道原始碼
 */
@Import(MemberTagServiceImpl.class)
public class MemberTagServiceImplTest extends BaseDbUnitTest {

    @Resource
    private MemberTagServiceImpl tagService;

    @Resource
    private MemberTagMapper tagMapper;

    @MockitoBean
    private MemberUserService memberUserService;

    @Test
    public void testCreateTag_success() {
        // 準備引數
        MemberTagCreateReqVO reqVO = randomPojo(MemberTagCreateReqVO.class);

        // 呼叫
        Long tagId = tagService.createTag(reqVO);
        // 斷言
        assertNotNull(tagId);
        MemberTagDO tag = tagMapper.selectById(tagId);
        assertPojoEquals(reqVO, tag);
    }

    @Test
    public void testUpdateTag_success() {
        // mock 資料
        MemberTagDO dbTag = randomPojo(MemberTagDO.class);
        tagMapper.insert(dbTag);// @Sql: 先插入出一條存在的資料
        // 準備引數
        MemberTagUpdateReqVO reqVO = randomPojo(MemberTagUpdateReqVO.class, o -> {
            o.setId(dbTag.getId()); // 設定更新的 ID
        });

        // 呼叫
        tagService.updateTag(reqVO);
        // 斷言
        MemberTagDO tag = tagMapper.selectById(reqVO.getId()); // 取得最新的
        assertPojoEquals(reqVO, tag);
    }

    @Test
    public void testUpdateTag_notExists() {
        // 準備引數
        MemberTagUpdateReqVO reqVO = randomPojo(MemberTagUpdateReqVO.class);

        // 呼叫，並斷言異常
        assertServiceException(() -> tagService.updateTag(reqVO), TAG_NOT_EXISTS);
    }

    @Test
    public void testDeleteTag_success() {
        // mock 資料
        MemberTagDO dbTag = randomPojo(MemberTagDO.class);
        tagMapper.insert(dbTag);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbTag.getId();

        // 呼叫
        tagService.deleteTag(id);
        // 斷言：資料已經被刪除
        assertNull(tagMapper.selectById(id));
    }

    @Test
    public void testDeleteTag_notExists() {
        // 準備引數
        Long id = randomLongId();

        // 呼叫，並斷言異常
        assertServiceException(() -> tagService.deleteTag(id), TAG_NOT_EXISTS);
    }

    @Test
    public void testCreateTag_nameExists() {
        // mock 資料
        MemberTagDO dbTag = randomPojo(MemberTagDO.class, o -> o.setName("高價值"));
        tagMapper.insert(dbTag);
        // 準備引數（名稱已經被使用）
        MemberTagCreateReqVO reqVO = new MemberTagCreateReqVO();
        reqVO.setName("高價值");

        // 呼叫，並斷言異常
        assertServiceException(() -> tagService.createTag(reqVO), TAG_NAME_EXISTS);
        // 斷言：沒有新增標籤
        assertEquals(1, tagMapper.selectCount());
    }

    @Test
    public void testUpdateTag_nameExists() {
        // mock 資料
        MemberTagDO dbTag = randomPojo(MemberTagDO.class, o -> o.setName("高價值"));
        tagMapper.insert(dbTag);
        MemberTagDO otherTag = randomPojo(MemberTagDO.class, o -> o.setName("新使用者"));
        tagMapper.insert(otherTag);
        // 準備引數（名稱屬於另一個標籤）
        MemberTagUpdateReqVO reqVO = new MemberTagUpdateReqVO().setId(dbTag.getId());
        reqVO.setName("新使用者");

        // 呼叫，並斷言異常
        assertServiceException(() -> tagService.updateTag(reqVO), TAG_NAME_EXISTS);
        // 斷言：標籤沒有被修改
        assertEquals("高價值", tagMapper.selectById(dbTag.getId()).getName());
    }

    @Test
    public void testUpdateTag_sameName() {
        // mock 資料
        MemberTagDO dbTag = randomPojo(MemberTagDO.class, o -> o.setName("高價值"));
        tagMapper.insert(dbTag);
        // 準備引數（名稱不變）
        MemberTagUpdateReqVO reqVO = new MemberTagUpdateReqVO().setId(dbTag.getId());
        reqVO.setName("高價值");

        // 呼叫：名稱是自己的，不算重複
        tagService.updateTag(reqVO);
        // 斷言
        assertEquals("高價值", tagMapper.selectById(dbTag.getId()).getName());
    }

    @Test
    public void testDeleteTag_hasUser() {
        // mock 資料
        MemberTagDO dbTag = randomPojo(MemberTagDO.class);
        tagMapper.insert(dbTag);
        // 準備引數
        Long id = dbTag.getId();
        // mock 方法（標籤下有使用者）
        when(memberUserService.getUserCountByTagId(eq(id))).thenReturn(1L);

        // 呼叫，並斷言異常
        assertServiceException(() -> tagService.deleteTag(id), TAG_HAS_USER);
        // 斷言：標籤沒有被刪除
        assertNotNull(tagMapper.selectById(id));
    }

    @Test
    public void testGetTagPage() {
        // mock 資料
        MemberTagDO dbTag = randomPojo(MemberTagDO.class, o -> { // 等會查詢到
            o.setName("test");
            o.setCreateTime(buildTime(2023, 2, 18));
        });
        tagMapper.insert(dbTag);
        // 測試 name 不匹配
        tagMapper.insert(cloneIgnoreId(dbTag, o -> o.setName("ne")));
        // 測試 createTime 不匹配
        tagMapper.insert(cloneIgnoreId(dbTag, o -> o.setCreateTime(null)));
        // 準備引數
        MemberTagPageReqVO reqVO = new MemberTagPageReqVO();
        reqVO.setName("test");
        reqVO.setCreateTime(buildBetweenTime(2023, 2, 1, 2023, 2, 28));

        // 呼叫
        PageResult<MemberTagDO> pageResult = tagService.getTagPage(reqVO);
        // 斷言
        assertEquals(1, pageResult.getTotal());
        assertEquals(1, pageResult.getList().size());
        assertPojoEquals(dbTag, pageResult.getList().get(0));
    }

}
