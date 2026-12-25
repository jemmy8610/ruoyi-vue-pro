package cn.iocoder.yudao.module.infra.service.demo.demo01;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.infra.controller.admin.demo.demo01.vo.Demo01ContactPageReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.demo.demo01.vo.Demo01ContactSaveReqVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.demo.demo01.Demo01ContactDO;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 示例聯絡人 Service 介面
 *
 * @author 芋道原始碼
 */
public interface Demo01ContactService {

    /**
     * 建立示例聯絡人
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createDemo01Contact(@Valid Demo01ContactSaveReqVO createReqVO);

    /**
     * 更新示例聯絡人
     *
     * @param updateReqVO 更新資訊
     */
    void updateDemo01Contact(@Valid Demo01ContactSaveReqVO updateReqVO);

    /**
     * 刪除示例聯絡人
     *
     * @param id 編號
     */
    void deleteDemo01Contact(Long id);

    /**
     * 批次刪除示例聯絡人
     *
     * @param ids 編號
     */
    void deleteDemo01ContactList(List<Long> ids);

    /**
     * 獲得示例聯絡人
     *
     * @param id 編號
     * @return 示例聯絡人
     */
    Demo01ContactDO getDemo01Contact(Long id);

    /**
     * 獲得示例聯絡人分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 示例聯絡人分頁
     */
    PageResult<Demo01ContactDO> getDemo01ContactPage(Demo01ContactPageReqVO pageReqVO);

}