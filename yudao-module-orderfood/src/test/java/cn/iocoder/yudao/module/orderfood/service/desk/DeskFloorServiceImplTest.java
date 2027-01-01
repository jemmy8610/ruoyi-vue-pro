package cn.iocoder.yudao.module.orderfood.service.desk;

import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskFloorSaveReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskFloorSummaryRespVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskFloorDO;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskFloorMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskMapper;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.util.Collections;
import java.util.Map;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.orderfood.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * {@link DeskFloorServiceImpl} 單元測試
 */
class DeskFloorServiceImplTest extends BaseMockitoUnitTest {

    @InjectMocks
    private DeskFloorServiceImpl deskFloorService;

    @Mock
    private DeskFloorMapper deskFloorMapper;

    @Mock
    private DeskMapper deskMapper;

    @Test
    void testCreateDeskFloor_duplicateName() {
        DeskFloorSaveReqVO req = new DeskFloorSaveReqVO();
        req.setStoreName("總店");
        req.setName("1F");
        req.setSortOrder(1);
        req.setStatus(1);

        when(deskFloorMapper.selectByStoreAndName("總店", "1F"))
                .thenReturn(DeskFloorDO.builder().id(10L).storeName("總店").name("1F").build());

        assertServiceException(() -> deskFloorService.createDeskFloor(req), DESK_FLOOR_NAME_DUPLICATE);
        verify(deskFloorMapper, never()).insert(any(DeskFloorDO.class));
    }

    @Test
    void testDeleteDeskFloor_blockedWhenDesksExist() {
        when(deskFloorMapper.selectById(10L))
                .thenReturn(DeskFloorDO.builder().id(10L).storeName("總店").name("1F").build());
        when(deskMapper.selectCountByFloorId(10L)).thenReturn(2L);

        assertServiceException(() -> deskFloorService.deleteDeskFloor(10L), DESK_FLOOR_HAS_DESKS);
        verify(deskFloorMapper, never()).deleteById(10L);

        when(deskMapper.selectCountByFloorId(10L)).thenReturn(0L);
        deskFloorService.deleteDeskFloor(10L);
        verify(deskFloorMapper, times(1)).deleteById(10L);
    }

    @Test
    void testGetDeskFloorSummary_autoHideAndUnassignedCount() {
        // 無啟用中樓層 -> hasActiveFloors=false，前端自動隱藏樓層 UI
        when(deskFloorMapper.selectListByStore("總店", 1)).thenReturn(Collections.emptyList());
        when(deskMapper.selectFloorDeskCountMap("總店")).thenReturn(Collections.emptyMap());

        DeskFloorSummaryRespVO emptySummary = deskFloorService.getDeskFloorSummary("總店");
        assertFalse(emptySummary.getHasActiveFloors());
        assertEquals(0L, emptySummary.getUnassignedDeskCount());
        verify(deskMapper, never()).selectUnassignedFloorCount(any());

        // 有啟用中樓層 -> hasActiveFloors=true，回傳未分樓層桌數
        DeskFloorDO f1 = DeskFloorDO.builder().id(1L).storeName("總店").name("1F").sortOrder(1).status(1).build();
        when(deskFloorMapper.selectListByStore("總店", 1)).thenReturn(Collections.singletonList(f1));
        when(deskMapper.selectFloorDeskCountMap("總店")).thenReturn(Map.of(1L, 5L));
        when(deskMapper.selectUnassignedFloorCount("總店")).thenReturn(3L);

        DeskFloorSummaryRespVO activeSummary = deskFloorService.getDeskFloorSummary("總店");
        assertTrue(activeSummary.getHasActiveFloors());
        assertEquals(1, activeSummary.getFloors().size());
        assertEquals(5L, activeSummary.getFloors().get(0).getDeskCount());
        assertEquals(3L, activeSummary.getUnassignedDeskCount());
    }

}
