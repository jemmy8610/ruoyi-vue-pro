package cn.iocoder.yudao.module.orderfood.service.desk;

import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.*;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskFloorDO;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskCategoryMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskFloorMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskMapper;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.util.Arrays;
import java.util.Collections;

import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.module.orderfood.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * {@link DeskServiceImpl} 單元測試
 */
class DeskServiceImplTest extends BaseMockitoUnitTest {

    @InjectMocks
    private DeskServiceImpl deskService;

    @Mock
    private DeskMapper deskMapper;

    @Mock
    private DeskCategoryMapper deskCategoryMapper;

    @Mock
    private DeskFloorMapper deskFloorMapper;

    @Test
    void testCreateDesk_floorRuleAndStoreIsolation() {
        DeskSaveReqVO req = new DeskSaveReqVO();
        req.setStoreName("總店");
        req.setNumber("A1");
        req.setName("窗邊雙人桌");
        req.setStatus(1);

        // 門店已啟用樓層但未填 floorId -> 擋下
        when(deskMapper.selectByStoreAndNumber("總店", "A1")).thenReturn(null);
        when(deskFloorMapper.selectActiveCountByStore("總店")).thenReturn(1L);
        assertServiceException(() -> deskService.createDesk(req), DESK_FLOOR_REQUIRED);

        // 綁定別家門店的樓層 -> 擋下
        req.setFloorId(99L);
        when(deskFloorMapper.selectById(99L))
                .thenReturn(DeskFloorDO.builder().id(99L).storeName("信義店").name("1F").status(1).build());
        assertServiceException(() -> deskService.createDesk(req), DESK_FLOOR_STORE_MISMATCH);

        // 門店無樓層時，floorId 為 null 可直接建立
        req.setFloorId(null);
        when(deskFloorMapper.selectActiveCountByStore("總店")).thenReturn(0L);
        doAnswer(inv -> {
            DeskDO d = inv.getArgument(0);
            d.setId(1L);
            return 1;
        }).when(deskMapper).insert(any(DeskDO.class));
        assertEquals(1L, deskService.createDesk(req));
    }

    @Test
    void testBatchCreateDesks_rangeLimitAndDuplicates() {
        DeskBatchCreateReqVO req = new DeskBatchCreateReqVO();
        req.setStoreName("總店");
        req.setPrefix("A");
        req.setStartNumber(10);
        req.setEndNumber(5);
        req.setStatus(1);
        assertServiceException(() -> deskService.batchCreateDesks(req), DESK_BATCH_RANGE_INVALID);

        req.setStartNumber(1);
        req.setEndNumber(205);
        assertServiceException(() -> deskService.batchCreateDesks(req), DESK_BATCH_LIMIT_EXCEEDED);

        req.setStartNumber(1);
        req.setEndNumber(3);
        when(deskFloorMapper.selectActiveCountByStore("總店")).thenReturn(0L);
        when(deskMapper.selectByStoreAndNumbers(eq("總店"), anyCollection()))
                .thenReturn(Collections.singletonList(DeskDO.builder().id(2L).number("A2").build()));
        assertServiceException(() -> deskService.batchCreateDesks(req), DESK_NUMBER_DUPLICATE, "A2");

        when(deskMapper.selectByStoreAndNumbers(eq("總店"), anyCollection())).thenReturn(Collections.emptyList());
        int created = deskService.batchCreateDesks(req);
        assertEquals(3, created);
        verify(deskMapper, times(3)).insert(any(DeskDO.class));
    }

    @Test
    void testBatchAssignFloor_selectedAndAllUnassigned() {
        when(deskFloorMapper.selectById(10L))
                .thenReturn(DeskFloorDO.builder().id(10L).storeName("總店").name("1F").status(1).build());

        // 跨店桌號被擋下
        DeskBatchAssignFloorReqVO crossReq = new DeskBatchAssignFloorReqVO();
        crossReq.setStoreName("總店");
        crossReq.setFloorId(10L);
        crossReq.setDeskIds(Arrays.asList(1L, 2L));
        when(deskMapper.selectByIds(anyCollection())).thenReturn(Arrays.asList(
                DeskDO.builder().id(1L).storeName("總店").build(),
                DeskDO.builder().id(2L).storeName("信義店").build()));
        assertServiceException(() -> deskService.batchAssignFloor(crossReq), DESK_ASSIGN_STORE_MISMATCH);

        // 全部未分樓層批次指定
        DeskBatchAssignFloorReqVO allReq = new DeskBatchAssignFloorReqVO();
        allReq.setStoreName("總店");
        allReq.setFloorId(10L);
        allReq.setAssignAllUnassigned(true);
        when(deskMapper.updateFloorForUnassignedByStore("總店", 10L)).thenReturn(4);
        assertEquals(4, deskService.batchAssignFloor(allReq));
    }

}
