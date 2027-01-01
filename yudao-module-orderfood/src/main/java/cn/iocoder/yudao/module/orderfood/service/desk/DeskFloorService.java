package cn.iocoder.yudao.module.orderfood.service.desk;

import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskFloorRespVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskFloorSaveReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskFloorSummaryRespVO;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 門店樓層 Service 介面
 */
public interface DeskFloorService {

    Long createDeskFloor(@Valid DeskFloorSaveReqVO createReqVO);

    void updateDeskFloor(@Valid DeskFloorSaveReqVO updateReqVO);

    void deleteDeskFloor(Long id);

    List<DeskFloorRespVO> getDeskFloorList(String storeName, Integer status);

    DeskFloorSummaryRespVO getDeskFloorSummary(String storeName);

}
