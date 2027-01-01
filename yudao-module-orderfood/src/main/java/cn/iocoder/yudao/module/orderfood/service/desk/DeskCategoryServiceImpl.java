package cn.iocoder.yudao.module.orderfood.service.desk;

import cn.hutool.core.util.StrUtil;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.object.BeanUtils;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskCategoryPageReqVO;
import cn.iocoder.yudao.module.orderfood.controller.admin.desk.vo.DeskCategorySaveReqVO;
import cn.iocoder.yudao.module.orderfood.dal.dataobject.desk.DeskCategoryDO;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskCategoryMapper;
import cn.iocoder.yudao.module.orderfood.dal.mysql.desk.DeskMapper;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.util.List;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.orderfood.enums.ErrorCodeConstants.DESK_CATEGORY_HAS_DESKS;
import static cn.iocoder.yudao.module.orderfood.enums.ErrorCodeConstants.DESK_CATEGORY_NOT_EXISTS;

/**
 * 桌號分類 Service 實作類
 */
@Service
@Validated
public class DeskCategoryServiceImpl implements DeskCategoryService {

    private static final String DEFAULT_STORE_NAME = "總店";

    @Resource
    private DeskCategoryMapper deskCategoryMapper;

    @Resource
    private DeskMapper deskMapper;

    @Override
    public Long createDeskCategory(DeskCategorySaveReqVO createReqVO) {
        DeskCategoryDO category = BeanUtils.toBean(createReqVO, DeskCategoryDO.class);
        normalize(category);
        deskCategoryMapper.insert(category);
        return category.getId();
    }

    @Override
    public void updateDeskCategory(DeskCategorySaveReqVO updateReqVO) {
        DeskCategoryDO existing = validateExists(updateReqVO.getId());
        String targetStore = resolveStoreName(updateReqVO.getStoreName());
        // 若該分類底下已有桌號，不允許更改所屬門店，避免跨店關聯
        if (!targetStore.equals(existing.getStoreName())) {
            Long deskCount = deskMapper.selectCountByCategoryId(existing.getId());
            if (deskCount != null && deskCount > 0) {
                throw exception(DESK_CATEGORY_HAS_DESKS);
            }
        }
        DeskCategoryDO updateObj = BeanUtils.toBean(updateReqVO, DeskCategoryDO.class);
        normalize(updateObj);
        deskCategoryMapper.updateById(updateObj);
    }

    @Override
    public void deleteDeskCategory(Long id) {
        validateExists(id);
        Long deskCount = deskMapper.selectCountByCategoryId(id);
        if (deskCount != null && deskCount > 0) {
            throw exception(DESK_CATEGORY_HAS_DESKS);
        }
        deskCategoryMapper.deleteById(id);
    }

    @Override
    public DeskCategoryDO getDeskCategory(Long id) {
        return deskCategoryMapper.selectById(id);
    }

    @Override
    public PageResult<DeskCategoryDO> getDeskCategoryPage(DeskCategoryPageReqVO pageReqVO) {
        return deskCategoryMapper.selectPage(pageReqVO);
    }

    @Override
    public List<DeskCategoryDO> getDeskCategoryExportList(DeskCategoryPageReqVO pageReqVO) {
        return deskCategoryMapper.selectList(pageReqVO);
    }

    @Override
    public List<DeskCategoryDO> getSimpleDeskCategoryList(String storeName) {
        return deskCategoryMapper.selectSimpleList(StrUtil.trimToNull(storeName));
    }

    private DeskCategoryDO validateExists(Long id) {
        DeskCategoryDO category = id == null ? null : deskCategoryMapper.selectById(id);
        if (category == null) {
            throw exception(DESK_CATEGORY_NOT_EXISTS);
        }
        return category;
    }

    private void normalize(DeskCategoryDO category) {
        category.setStoreName(resolveStoreName(category.getStoreName()));
        category.setName(StrUtil.trim(category.getName()));
        if (category.getSort() == null) {
            category.setSort(0);
        }
        if (category.getStatus() == null) {
            category.setStatus(0);
        }
    }

    private String resolveStoreName(String storeName) {
        return StrUtil.isBlank(storeName) ? DEFAULT_STORE_NAME : storeName.trim();
    }

}
