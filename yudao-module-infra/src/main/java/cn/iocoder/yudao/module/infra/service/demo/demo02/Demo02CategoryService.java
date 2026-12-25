package cn.iocoder.yudao.module.infra.service.demo.demo02;

import cn.iocoder.yudao.module.infra.controller.admin.demo.demo02.vo.Demo02CategoryListReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.demo.demo02.vo.Demo02CategorySaveReqVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.demo.demo02.Demo02CategoryDO;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 示例分類 Service 介面
 *
 * @author 芋道原始碼
 */
public interface Demo02CategoryService {

    /**
     * 建立示例分類
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createDemo02Category(@Valid Demo02CategorySaveReqVO createReqVO);

    /**
     * 更新示例分類
     *
     * @param updateReqVO 更新資訊
     */
    void updateDemo02Category(@Valid Demo02CategorySaveReqVO updateReqVO);

    /**
     * 刪除示例分類
     *
     * @param id 編號
     */
    void deleteDemo02Category(Long id);

    /**
     * 獲得示例分類
     *
     * @param id 編號
     * @return 示例分類
     */
    Demo02CategoryDO getDemo02Category(Long id);

    /**
     * 獲得示例分類列表
     *
     * @param listReqVO 查詢條件
     * @return 示例分類列表
     */
    List<Demo02CategoryDO> getDemo02CategoryList(Demo02CategoryListReqVO listReqVO);

}