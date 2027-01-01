package cn.iocoder.yudao.module.orderfood.service.desk;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskFloorRespVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskFloorSaveReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskFloorSummaryRespVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskFloorDO;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskFloorMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskMapper;
import jakarta.annotation.Resource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.util.List;
import java.util.Map;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.orderfood.enums.ErrorCodeConstants.*;

/**
 * 門店樓層 Service 實作類
 */
@Service
@Validated
public class DeskFloorServiceImpl implements DeskFloorService {

    private static final String DEFAULT_STORE_NAME = "總店";
    public static final int STATUS_ENABLE = 1;

    @Resource
    private DeskFloorMapper deskFloorMapper;

    @Resource
    private DeskMapper deskMapper;

    @Override
    public Long createDeskFloor(DeskFloorSaveReqVO createReqVO) {
        String storeName = resolveStoreName(createReqVO.getStoreName());
        String floorName = StrUtil.trim(createReqVO.getName());
        validateNameUnique(null, storeName, floorName);

        DeskFloorDO floor = DeskFloorDO.builder()
                .storeName(storeName)
                .name(floorName)
                .sortOrder(createReqVO.getSortOrder() == null ? 0 : createReqVO.getSortOrder())
                .status(createReqVO.getStatus() == null ? STATUS_ENABLE : createReqVO.getStatus())
                .build();
        try {
            deskFloorMapper.insert(floor);
        } catch (DuplicateKeyException e) {
            throw exception(DESK_FLOOR_NAME_DUPLICATE);
        }
        return floor.getId();
    }

    @Override
    public void updateDeskFloor(DeskFloorSaveReqVO updateReqVO) {
        DeskFloorDO existing = validateExists(updateReqVO.getId());
        String storeName = resolveStoreName(updateReqVO.getStoreName());
        String floorName = StrUtil.trim(updateReqVO.getName());
        // 若樓層下仍有桌號，不允許變更所屬門店，避免破壞複合外鍵
        if (!storeName.equals(existing.getStoreName())) {
            Long deskCount = deskMapper.selectCountByFloorId(existing.getId());
            if (deskCount != null && deskCount > 0) {
                throw exception(DESK_FLOOR_HAS_DESKS);
            }
        }
        validateNameUnique(existing.getId(), storeName, floorName);

        DeskFloorDO updateObj = DeskFloorDO.builder()
                .id(existing.getId())
                .storeName(storeName)
                .name(floorName)
                .sortOrder(updateReqVO.getSortOrder() == null ? 0 : updateReqVO.getSortOrder())
                .status(updateReqVO.getStatus() == null ? STATUS_ENABLE : updateReqVO.getStatus())
                .build();
        try {
            deskFloorMapper.updateById(updateObj);
        } catch (DuplicateKeyException e) {
            throw exception(DESK_FLOOR_NAME_DUPLICATE);
        }
    }

    @Override
    public void deleteDeskFloor(Long id) {
        validateExists(id);
        Long deskCount = deskMapper.selectCountByFloorId(id);
        if (deskCount != null && deskCount > 0) {
            throw exception(DESK_FLOOR_HAS_DESKS);
        }
        deskFloorMapper.deleteById(id);
    }

    @Override
    public List<DeskFloorRespVO> getDeskFloorList(String storeName, Integer status) {
        String resolvedStore = StrUtil.trimToNull(storeName);
        List<DeskFloorDO> floors = deskFloorMapper.selectListByStore(resolvedStore, status);
        Map<Long, Long> countMap = deskMapper.selectFloorDeskCountMap(resolvedStore);
        return floors.stream().map(floor -> {
            DeskFloorRespVO vo = BeanUtils.toBean(floor, DeskFloorRespVO.class);
            vo.setDeskCount(countMap.getOrDefault(floor.getId(), 0L));
            return vo;
        }).toList();
    }

    @Override
    public DeskFloorSummaryRespVO getDeskFloorSummary(String storeName) {
        String resolvedStore = StrUtil.trimToNull(storeName);
        List<DeskFloorRespVO> activeFloors = getDeskFloorList(resolvedStore, STATUS_ENABLE);
        boolean hasActiveFloors = !activeFloors.isEmpty();
        Long unassignedCount = hasActiveFloors ? deskMapper.selectUnassignedFloorCount(resolvedStore) : 0L;

        DeskFloorSummaryRespVO summary = new DeskFloorSummaryRespVO();
        summary.setHasActiveFloors(hasActiveFloors);
        summary.setFloors(activeFloors);
        summary.setUnassignedDeskCount(unassignedCount == null ? 0L : unassignedCount);
        return summary;
    }

    private DeskFloorDO validateExists(Long id) {
        DeskFloorDO floor = id == null ? null : deskFloorMapper.selectById(id);
        if (floor == null) {
            throw exception(DESK_FLOOR_NOT_EXISTS);
        }
        return floor;
    }

    private void validateNameUnique(Long excludeId, String storeName, String floorName) {
        DeskFloorDO existing = deskFloorMapper.selectByStoreAndName(storeName, floorName);
        if (existing != null && !existing.getId().equals(excludeId)) {
            throw exception(DESK_FLOOR_NAME_DUPLICATE);
        }
    }

    private String resolveStoreName(String storeName) {
        return StrUtil.isBlank(storeName) ? DEFAULT_STORE_NAME : storeName.trim();
    }

}
