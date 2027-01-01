package cn.iocoder.yudao.module.orderfood.service.desk;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.*;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 門店桌號 Service 介面
 */
public interface DeskService {

    Long createDesk(@Valid DeskSaveReqVO createReqVO);

    int batchCreateDesks(@Valid DeskBatchCreateReqVO batchReqVO);

    void updateDesk(@Valid DeskSaveReqVO updateReqVO);

    int batchAssignFloor(@Valid DeskBatchAssignFloorReqVO reqVO);

    void deleteDesk(Long id);

    DeskRespVO getDesk(Long id);

    PageResult<DeskRespVO> getDeskPage(DeskPageReqVO pageReqVO);

    List<DeskRespVO> getDeskExportList(DeskPageReqVO pageReqVO);

    DeskImportRespVO importDesks(List<DeskImportExcelVO> importList);

}
