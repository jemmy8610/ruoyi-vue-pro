package cn.iocoder.yudao.module.orderfood.service.desk;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.collection.CollectionUtils;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.*;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskCategoryDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskDO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskFloorDO;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskCategoryMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskFloorMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskMapper;
import jakarta.annotation.Resource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.util.*;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.orderfood.enums.ErrorCodeConstants.*;

/**
 * 門店桌號 Service 實作類
 */
@Service
@Validated
public class DeskServiceImpl implements DeskService {

    private static final String DEFAULT_STORE_NAME = "總店";
    private static final int MAX_BATCH_CREATE_COUNT = 200;

    @Resource
    private DeskMapper deskMapper;

    @Resource
    private DeskCategoryMapper deskCategoryMapper;

    @Resource
    private DeskFloorMapper deskFloorMapper;

    @Override
    public Long createDesk(DeskSaveReqVO createReqVO) {
        String storeName = resolveStoreName(createReqVO.getStoreName());
        String number = StrUtil.trim(createReqVO.getNumber());
        validateNumberUnique(null, storeName, number);
        validateCategory(createReqVO.getCategoryId(), storeName);
        validateFloorForCreate(createReqVO.getFloorId(), storeName);

        DeskDO desk = DeskDO.builder()
                .storeName(storeName)
                .categoryId(createReqVO.getCategoryId())
                .floorId(createReqVO.getFloorId())
                .number(number)
                .name(StrUtil.trim(createReqVO.getName()))
                .picUrl(StrUtil.nullToEmpty(createReqVO.getPicUrl()).trim())
                .remark(StrUtil.nullToEmpty(createReqVO.getRemark()).trim())
                .orderCount(0)
                .consumeAmount(BigDecimal.ZERO)
                .status(createReqVO.getStatus())
                .build();
        try {
            deskMapper.insert(desk);
        } catch (DuplicateKeyException e) {
            throw exception(DESK_NUMBER_DUPLICATE, number);
        }
        return desk.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchCreateDesks(DeskBatchCreateReqVO batchReqVO) {
        if (batchReqVO.getStartNumber() > batchReqVO.getEndNumber()) {
            throw exception(DESK_BATCH_RANGE_INVALID);
        }
        int totalCount = batchReqVO.getEndNumber() - batchReqVO.getStartNumber() + 1;
        if (totalCount > MAX_BATCH_CREATE_COUNT) {
            throw exception(DESK_BATCH_LIMIT_EXCEEDED);
        }

        String storeName = resolveStoreName(batchReqVO.getStoreName());
        validateFloorForCreate(batchReqVO.getFloorId(), storeName);

        String prefix = StrUtil.trim(batchReqVO.getPrefix());
        String remark = StrUtil.nullToEmpty(batchReqVO.getRemark()).trim();
        List<String> numbers = new ArrayList<>(totalCount);
        for (int i = batchReqVO.getStartNumber(); i <= batchReqVO.getEndNumber(); i++) {
            String number = prefix + i;
            if (number.length() > 50) {
                throw exception(DESK_BATCH_RANGE_INVALID);
            }
            numbers.add(number);
        }

        List<DeskDO> duplicates = deskMapper.selectByStoreAndNumbers(storeName, numbers);
        if (CollUtil.isNotEmpty(duplicates)) {
            throw exception(DESK_NUMBER_DUPLICATE, duplicates.get(0).getNumber());
        }

        for (String number : numbers) {
            DeskDO desk = DeskDO.builder()
                    .storeName(storeName)
                    .floorId(batchReqVO.getFloorId())
                    .number(number)
                    .name(number)
                    .picUrl("")
                    .remark(remark)
                    .orderCount(0)
                    .consumeAmount(BigDecimal.ZERO)
                    .status(batchReqVO.getStatus())
                    .build();
            try {
                deskMapper.insert(desk);
            } catch (DuplicateKeyException e) {
                throw exception(DESK_NUMBER_DUPLICATE, number);
            }
        }
        return numbers.size();
    }

    @Override
    public void updateDesk(DeskSaveReqVO updateReqVO) {
        DeskDO existing = validateDeskExists(updateReqVO.getId());
        String storeName = resolveStoreName(updateReqVO.getStoreName());
        String number = StrUtil.trim(updateReqVO.getNumber());

        validateNumberUnique(existing.getId(), storeName, number);
        validateCategory(updateReqVO.getCategoryId(), storeName);
        validateFloorForUpdate(updateReqVO.getFloorId(), existing.getFloorId(), storeName, existing.getStoreName());

        DeskDO updateObj = DeskDO.builder()
                .id(existing.getId())
                .storeName(storeName)
                .categoryId(updateReqVO.getCategoryId())
                .floorId(updateReqVO.getFloorId())
                .number(number)
                .name(StrUtil.trim(updateReqVO.getName()))
                .picUrl(StrUtil.nullToEmpty(updateReqVO.getPicUrl()).trim())
                .remark(StrUtil.nullToEmpty(updateReqVO.getRemark()).trim())
                .status(updateReqVO.getStatus())
                .build();
        try {
            deskMapper.updateById(updateObj);
        } catch (DuplicateKeyException e) {
            throw exception(DESK_NUMBER_DUPLICATE, number);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchAssignFloor(DeskBatchAssignFloorReqVO reqVO) {
        String storeName = resolveStoreName(reqVO.getStoreName());
        validateActiveFloor(reqVO.getFloorId(), storeName);

        if (Boolean.TRUE.equals(reqVO.getAssignAllUnassigned())) {
            return deskMapper.updateFloorForUnassignedByStore(storeName, reqVO.getFloorId());
        }

        if (CollUtil.isEmpty(reqVO.getDeskIds())) {
            return 0;
        }
        Set<Long> uniqueIds = new LinkedHashSet<>(reqVO.getDeskIds());
        List<DeskDO> desks = deskMapper.selectByIds(uniqueIds);
        if (desks.size() != uniqueIds.size()) {
            throw exception(DESK_NOT_EXISTS);
        }
        for (DeskDO desk : desks) {
            if (!storeName.equals(desk.getStoreName())) {
                throw exception(DESK_ASSIGN_STORE_MISMATCH);
            }
        }
        return deskMapper.updateFloorByIds(storeName, uniqueIds, reqVO.getFloorId());
    }

    @Override
    public void deleteDesk(Long id) {
        validateDeskExists(id);
        deskMapper.deleteById(id);
    }

    @Override
    public DeskRespVO getDesk(Long id) {
        DeskDO desk = deskMapper.selectById(id);
        if (desk == null) {
            return null;
        }
        return enrichRespList(Collections.singletonList(desk)).get(0);
    }

    @Override
    public PageResult<DeskRespVO> getDeskPage(DeskPageReqVO pageReqVO) {
        PageResult<DeskDO> pageResult = deskMapper.selectPage(pageReqVO);
        return new PageResult<>(enrichRespList(pageResult.getList()), pageResult.getTotal());
    }

    @Override
    public List<DeskRespVO> getDeskExportList(DeskPageReqVO pageReqVO) {
        return enrichRespList(deskMapper.selectList(pageReqVO));
    }

    @Override
    public DeskImportRespVO importDesks(List<DeskImportExcelVO> importList) {
        if (CollUtil.isEmpty(importList)) {
            throw exception(DESK_IMPORT_LIST_EMPTY);
        }
        List<String> createNumbers = new ArrayList<>();
        Map<String, String> failureReasons = new LinkedHashMap<>();

        int rowIndex = 1;
        for (DeskImportExcelVO row : importList) {
            rowIndex++;
            String storeName = resolveStoreName(row.getStoreName());
            String number = StrUtil.trim(row.getNumber());
            String name = StrUtil.trim(row.getName());
            String rowKey = StrUtil.isNotBlank(number) ? number : "第 " + rowIndex + " 列";

            if (StrUtil.isBlank(number)) {
                failureReasons.put(rowKey, "桌號不可為空");
                continue;
            }
            if (number.length() > 50) {
                failureReasons.put(rowKey, "桌號長度不可超過 50 個字元");
                continue;
            }
            if (StrUtil.isBlank(name)) {
                name = number;
            }
            if (name.length() > 100) {
                failureReasons.put(rowKey, "桌號名稱長度不可超過 100 個字元");
                continue;
            }

            if (deskMapper.selectByStoreAndNumber(storeName, number) != null) {
                failureReasons.put(rowKey, "同門店已存在相同桌號");
                continue;
            }

            // 解析桌號分類（選填）
            Long categoryId = null;
            if (StrUtil.isNotBlank(row.getCategoryName())) {
                DeskCategoryDO category = deskCategoryMapper.selectByStoreAndName(storeName, row.getCategoryName().trim());
                if (category == null) {
                    failureReasons.put(rowKey, "找不到桌號分類：" + row.getCategoryName().trim());
                    continue;
                }
                categoryId = category.getId();
            }

            // 解析樓層（門店已啟用樓層時必填）
            Long floorId = null;
            boolean hasActiveFloors = hasActiveFloors(storeName);
            if (StrUtil.isNotBlank(row.getFloorName())) {
                DeskFloorDO floor = deskFloorMapper.selectByStoreAndName(storeName, row.getFloorName().trim());
                if (floor == null) {
                    failureReasons.put(rowKey, "找不到樓層：" + row.getFloorName().trim());
                    continue;
                }
                if (!Integer.valueOf(DeskFloorServiceImpl.STATUS_ENABLE).equals(floor.getStatus())) {
                    failureReasons.put(rowKey, "樓層已停用：" + row.getFloorName().trim());
                    continue;
                }
                floorId = floor.getId();
            } else if (hasActiveFloors) {
                failureReasons.put(rowKey, "該門店已啟用樓層，請填寫樓層名稱");
                continue;
            }

            Integer status = "停用".equals(StrUtil.trim(row.getStatusText())) ? 0 : 1;
            DeskDO desk = DeskDO.builder()
                    .storeName(storeName)
                    .categoryId(categoryId)
                    .floorId(floorId)
                    .number(number)
                    .name(name)
                    .picUrl("")
                    .remark(StrUtil.nullToEmpty(row.getRemark()).trim())
                    .orderCount(0)
                    .consumeAmount(BigDecimal.ZERO)
                    .status(status)
                    .build();
            try {
                deskMapper.insert(desk);
                createNumbers.add(number);
            } catch (DuplicateKeyException e) {
                failureReasons.put(rowKey, "同門店已存在相同桌號");
            }
        }
        return DeskImportRespVO.builder()
                .createNumbers(createNumbers)
                .failureReasons(failureReasons)
                .build();
    }

    private List<DeskRespVO> enrichRespList(List<DeskDO> desks) {
        if (CollUtil.isEmpty(desks)) {
            return Collections.emptyList();
        }
        Set<Long> categoryIds = CollectionUtils.convertSet(desks, DeskDO::getCategoryId);
        categoryIds.remove(null);
        Map<Long, DeskCategoryDO> categoryMap = categoryIds.isEmpty()
                ? Collections.emptyMap()
                : CollectionUtils.convertMap(deskCategoryMapper.selectByIds(categoryIds), DeskCategoryDO::getId);

        Set<Long> floorIds = CollectionUtils.convertSet(desks, DeskDO::getFloorId);
        floorIds.remove(null);
        Map<Long, DeskFloorDO> floorMap = floorIds.isEmpty()
                ? Collections.emptyMap()
                : CollectionUtils.convertMap(deskFloorMapper.selectByIds(floorIds), DeskFloorDO::getId);

        return desks.stream().map(desk -> {
            DeskRespVO vo = BeanUtils.toBean(desk, DeskRespVO.class);
            if (desk.getCategoryId() != null) {
                DeskCategoryDO category = categoryMap.get(desk.getCategoryId());
                if (category != null) {
                    vo.setCategoryName(category.getName());
                }
            }
            if (desk.getFloorId() != null) {
                DeskFloorDO floor = floorMap.get(desk.getFloorId());
                if (floor != null) {
                    vo.setFloorName(floor.getName());
                }
            }
            return vo;
        }).toList();
    }

    private DeskDO validateDeskExists(Long id) {
        DeskDO desk = id == null ? null : deskMapper.selectById(id);
        if (desk == null) {
            throw exception(DESK_NOT_EXISTS);
        }
        return desk;
    }

    private void validateNumberUnique(Long excludeId, String storeName, String number) {
        DeskDO existing = deskMapper.selectByStoreAndNumber(storeName, number);
        if (existing != null && !existing.getId().equals(excludeId)) {
            throw exception(DESK_NUMBER_DUPLICATE, number);
        }
    }

    private void validateCategory(Long categoryId, String storeName) {
        if (categoryId == null) {
            return;
        }
        DeskCategoryDO category = deskCategoryMapper.selectById(categoryId);
        if (category == null) {
            throw exception(DESK_CATEGORY_NOT_EXISTS);
        }
        if (!storeName.equals(category.getStoreName())) {
            throw exception(DESK_CATEGORY_STORE_MISMATCH);
        }
    }

    private void validateFloorForCreate(Long floorId, String storeName) {
        boolean storeHasActiveFloors = hasActiveFloors(storeName);
        if (floorId == null) {
            if (storeHasActiveFloors) {
                throw exception(DESK_FLOOR_REQUIRED);
            }
            return;
        }
        validateActiveFloor(floorId, storeName);
    }

    private void validateFloorForUpdate(Long floorId, Long existingFloorId, String storeName, String existingStoreName) {
        if (floorId == null) {
            // 若原本已指定樓層，或跨店移動到已啟用樓層的門店，皆不可留空
            if (hasActiveFloors(storeName) && (existingFloorId != null || !storeName.equals(existingStoreName))) {
                throw exception(DESK_FLOOR_REQUIRED);
            }
            return;
        }
        DeskFloorDO floor = deskFloorMapper.selectById(floorId);
        if (floor == null) {
            throw exception(DESK_FLOOR_NOT_EXISTS);
        }
        if (!storeName.equals(floor.getStoreName())) {
            throw exception(DESK_FLOOR_STORE_MISMATCH);
        }
        // 新指派或變更樓層時，必須是啟用中的樓層；未變更原停用樓層則允許保留
        boolean changed = !floorId.equals(existingFloorId);
        if (changed && !Integer.valueOf(DeskFloorServiceImpl.STATUS_ENABLE).equals(floor.getStatus())) {
            throw exception(DESK_FLOOR_DISABLED);
        }
    }

    private void validateActiveFloor(Long floorId, String storeName) {
        DeskFloorDO floor = floorId == null ? null : deskFloorMapper.selectById(floorId);
        if (floor == null) {
            throw exception(DESK_FLOOR_NOT_EXISTS);
        }
        if (!storeName.equals(floor.getStoreName())) {
            throw exception(DESK_FLOOR_STORE_MISMATCH);
        }
        if (!Integer.valueOf(DeskFloorServiceImpl.STATUS_ENABLE).equals(floor.getStatus())) {
            throw exception(DESK_FLOOR_DISABLED);
        }
    }

    private boolean hasActiveFloors(String storeName) {
        Long count = deskFloorMapper.selectActiveCountByStore(storeName);
        return count != null && count > 0;
    }

    private String resolveStoreName(String storeName) {
        return StrUtil.isBlank(storeName) ? DEFAULT_STORE_NAME : storeName.trim();
    }

}
