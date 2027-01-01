package cn.iocoder.yudao.module.system.controller.app.notice;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.system.controller.app.notice.vo.AppNoticeRespVO;
import cn.iocoder.yudao.module.system.dal.dataobject.notice.NoticeDO;
import cn.iocoder.yudao.module.system.service.notice.NoticeService;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AppNoticeControllerTest extends BaseMockitoUnitTest {

    @InjectMocks
    private AppNoticeController appNoticeController;

    @Mock
    private NoticeService noticeService;

    @Test
    void testGetActiveNoticeList_filtersEnabledAndSanitizesHtml() {
        NoticeDO notice = new NoticeDO();
        notice.setId(5L);
        notice.setTitle("  營業時間調整  ");
        notice.setContent("<p>週六正常營業</p><p>週日公休&nbsp;10:00-20:00</p>");
        notice.setType(1);
        notice.setStatus(CommonStatusEnum.ENABLE.getStatus());

        when(noticeService.getNoticeListByStatus(CommonStatusEnum.ENABLE.getStatus(), 10))
                .thenReturn(List.of(notice));

        CommonResult<List<AppNoticeRespVO>> result = appNoticeController.getActiveNoticeList();

        verify(noticeService).getNoticeListByStatus(CommonStatusEnum.ENABLE.getStatus(), 10);
        assertTrue(result.isSuccess());
        assertEquals(1, result.getData().size());
        AppNoticeRespVO vo = result.getData().get(0);
        assertEquals(5L, vo.getId());
        assertEquals("營業時間調整", vo.getTitle());
        assertEquals("週六正常營業 週日公休 10:00-20:00", vo.getContent());
        assertEquals(1, vo.getType());
    }

}
