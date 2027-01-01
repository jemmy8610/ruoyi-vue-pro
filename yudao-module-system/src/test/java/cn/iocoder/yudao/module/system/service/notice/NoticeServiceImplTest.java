package cn.iocoder.yudao.module.system.service.notice;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.system.controller.admin.notice.vo.NoticePageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.notice.vo.NoticeSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.notice.NoticeDO;
import cn.iocoder.yudao.module.system.dal.mysql.notice.NoticeMapper;
import cn.iocoder.yudao.module.system.enums.notice.NoticeTypeEnum;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;

import jakarta.annotation.Resource;
import java.util.List;

import static cn.hutool.core.util.RandomUtil.randomEle;
import static cn.iocoder.yudao.framework.common.util.object.ObjectUtils.cloneIgnoreId;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomCommonStatus;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomLongId;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.randomPojo;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.NOTICE_NOT_FOUND;
import static org.junit.jupiter.api.Assertions.*;

@Import(NoticeServiceImpl.class)
class NoticeServiceImplTest extends BaseDbUnitTest {

    @Resource
    private NoticeServiceImpl noticeService;

    @Resource
    private NoticeMapper noticeMapper;

    @Test
    public void testGetNoticePage_success() {
        // 插入前置資料
        NoticeDO dbNotice = randomPojo(NoticeDO.class, o -> {
            o.setTitle("尼古拉斯趙四來啦！");
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
        });
        noticeMapper.insert(dbNotice);
        // 測試 title 不匹配
        noticeMapper.insert(cloneIgnoreId(dbNotice, o -> o.setTitle("尼古拉斯凱奇也來啦！")));
        // 測試 status 不匹配
        noticeMapper.insert(cloneIgnoreId(dbNotice, o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus())));
        // 準備引數
        NoticePageReqVO reqVO = new NoticePageReqVO();
        reqVO.setTitle("尼古拉斯趙四來啦！");
        reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus());

        // 呼叫
        PageResult<NoticeDO> pageResult = noticeService.getNoticePage(reqVO);
        // 驗證查詢結果經過篩選
        assertEquals(1, pageResult.getTotal());
        assertEquals(1, pageResult.getList().size());
        assertPojoEquals(dbNotice, pageResult.getList().get(0));
    }

    @Test
    public void testGetNotice_success() {
        // 插入前置資料
        NoticeDO dbNotice = randomPojo(NoticeDO.class);
        noticeMapper.insert(dbNotice);

        // 查詢
        NoticeDO notice = noticeService.getNotice(dbNotice.getId());

        // 驗證插入與讀取物件是否一致
        assertNotNull(notice);
        assertPojoEquals(dbNotice, notice);
    }

    @Test
    public void testCreateNotice_success() {
        // 準備引數
        NoticeSaveReqVO reqVO = randomPojo(NoticeSaveReqVO.class, o -> {
            o.setType(randomEle(NoticeTypeEnum.values()).getType());
            o.setStatus(randomCommonStatus());
        }).setId(null); // 避免 id 被賦值

        // 呼叫
        Long noticeId = noticeService.createNotice(reqVO);
        // 斷言：驗證插入屬性是否正確
        assertNotNull(noticeId);
        NoticeDO notice = noticeMapper.selectById(noticeId);
        assertPojoEquals(reqVO, notice, "id");
    }

    @Test
    public void testUpdateNotice_success() {
        // 準備引數
        Long id = randomLongId();
        NoticeSaveReqVO reqVO = randomPojo(NoticeSaveReqVO.class, o -> {
            o.setId(id);
            o.setType(randomEle(NoticeTypeEnum.values()).getType());
            o.setStatus(randomCommonStatus());
        });
        // mock 資料：插入前置資料
        noticeMapper.insert(randomPojo(NoticeDO.class, o -> o.setId(id)));

        // 呼叫
        noticeService.updateNotice(reqVO);
        // 斷言：檢驗是否更新成功
        NoticeDO notice = noticeMapper.selectById(id);
        assertPojoEquals(reqVO, notice);
    }

    @Test
    public void testDeleteNotice_success() {
        // 插入前置資料
        NoticeDO dbNotice = randomPojo(NoticeDO.class);
        noticeMapper.insert(dbNotice);

        // 刪除
        noticeService.deleteNotice(dbNotice.getId());

        // 檢查是否刪除成功
        assertNull(noticeMapper.selectById(dbNotice.getId()));
    }

    @Test
    public void testValidateNoticeExists_success() {
        // 插入前置資料
        NoticeDO dbNotice = randomPojo(NoticeDO.class);
        noticeMapper.insert(dbNotice);

        // 成功呼叫
        noticeService.validateNoticeExists(dbNotice.getId());
    }

    @Test
    public void testGetNoticeListByStatus_enabledOnlyAndOrderedAndLimited() {
        // 插入 12 筆啟用公告與 2 筆停用公告
        for (int i = 0; i < 12; i++) {
            noticeMapper.insert(randomPojo(NoticeDO.class, o -> {
                o.setId(null);
                o.setStatus(CommonStatusEnum.ENABLE.getStatus());
            }));
        }
        for (int i = 0; i < 2; i++) {
            noticeMapper.insert(randomPojo(NoticeDO.class, o -> {
                o.setId(null);
                o.setStatus(CommonStatusEnum.DISABLE.getStatus());
            }));
        }

        // 呼叫
        List<NoticeDO> list = noticeService.getNoticeListByStatus(CommonStatusEnum.ENABLE.getStatus(), 10);

        // 斷言：僅回傳啟用狀態、最多 10 筆、且依 id 倒序排列
        assertEquals(10, list.size());
        for (int i = 0; i < list.size(); i++) {
            assertEquals(CommonStatusEnum.ENABLE.getStatus(), list.get(i).getStatus());
            if (i > 0) {
                assertTrue(list.get(i - 1).getId() > list.get(i).getId());
            }
        }
    }

    @Test
    public void testValidateNoticeExists_noExists() {
        assertServiceException(() ->
                noticeService.validateNoticeExists(randomLongId()), NOTICE_NOT_FOUND);
    }

}
