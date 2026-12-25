package cn.iocoder.yudao.module.infra.service.demo.demo03.inner;

import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.infra.controller.admin.demo.demo03.inner.vo.Demo03StudentInnerPageReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.demo.demo03.inner.vo.Demo03StudentInnerSaveReqVO;
import cn.iocoder.yudao.module.infra.dal.dataobject.demo.demo03.Demo03CourseDO;
import cn.iocoder.yudao.module.infra.dal.dataobject.demo.demo03.Demo03GradeDO;
import cn.iocoder.yudao.module.infra.dal.dataobject.demo.demo03.Demo03StudentDO;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 學生 Service 介面
 *
 * @author 芋道原始碼
 */
public interface Demo03StudentInnerService {

    /**
     * 建立學生
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createDemo03Student(@Valid Demo03StudentInnerSaveReqVO createReqVO);

    /**
     * 更新學生
     *
     * @param updateReqVO 更新資訊
     */
    void updateDemo03Student(@Valid Demo03StudentInnerSaveReqVO updateReqVO);

    /**
     * 刪除學生
     *
     * @param id 編號
     */
    void deleteDemo03Student(Long id);

    /**
     * 批次刪除學生
     *
     * @param ids 編號
     */
    void deleteDemo03StudentList(List<Long> ids);

    /**
     * 獲得學生
     *
     * @param id 編號
     * @return 學生
     */
    Demo03StudentDO getDemo03Student(Long id);

    /**
     * 獲得學生分頁
     *
     * @param pageReqVO 分頁查詢
     * @return 學生分頁
     */
    PageResult<Demo03StudentDO> getDemo03StudentPage(Demo03StudentInnerPageReqVO pageReqVO);

    // ==================== 子表（學生課程） ====================

    /**
     * 獲得學生課程列表
     *
     * @param studentId 學生編號
     * @return 學生課程列表
     */
    List<Demo03CourseDO> getDemo03CourseListByStudentId(Long studentId);

    // ==================== 子表（學生班級） ====================

    /**
     * 獲得學生班級
     *
     * @param studentId 學生編號
     * @return 學生班級
     */
    Demo03GradeDO getDemo03GradeByStudentId(Long studentId);

}