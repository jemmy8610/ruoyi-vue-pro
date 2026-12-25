package cn.iocoder.yudao.module.infra.service.demo.demo03.erp;

import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.module.infra.controller.admin.demo.demo03.erp.vo.Demo03StudentErpPageReqVO;
import cn.iocoder.yudao.module.infra.controller.admin.demo.demo03.erp.vo.Demo03StudentErpSaveReqVO;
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
public interface Demo03StudentErpService {

    /**
     * 建立學生
     *
     * @param createReqVO 建立資訊
     * @return 編號
     */
    Long createDemo03Student(@Valid Demo03StudentErpSaveReqVO createReqVO);

    /**
     * 更新學生
     *
     * @param updateReqVO 更新資訊
     */
    void updateDemo03Student(@Valid Demo03StudentErpSaveReqVO updateReqVO);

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
    PageResult<Demo03StudentDO> getDemo03StudentPage(Demo03StudentErpPageReqVO pageReqVO);

    // ==================== 子表（學生課程） ====================

    /**
     * 獲得學生課程分頁
     *
     * @param pageReqVO 分頁查詢
     * @param studentId 學生編號
     * @return 學生課程分頁
     */
    PageResult<Demo03CourseDO> getDemo03CoursePage(PageParam pageReqVO, Long studentId);

    /**
     * 建立學生課程
     *
     * @param demo03Course 建立資訊
     * @return 編號
     */
    Long createDemo03Course(@Valid Demo03CourseDO demo03Course);

    /**
     * 更新學生課程
     *
     * @param demo03Course 更新資訊
     */
    void updateDemo03Course(@Valid Demo03CourseDO demo03Course);

    /**
     * 刪除學生課程
     *
     * @param id 編號
     */
    void deleteDemo03Course(Long id);

    /**
     * 批次刪除學生課程
     *
     * @param ids 編號
     */
    void deleteDemo03CourseList(List<Long> ids);

    /**
     * 獲得學生課程
     *
     * @param id 編號
     * @return 學生課程
     */
    Demo03CourseDO getDemo03Course(Long id);

    // ==================== 子表（學生班級） ====================

    /**
     * 獲得學生班級分頁
     *
     * @param pageReqVO 分頁查詢
     * @param studentId 學生編號
     * @return 學生班級分頁
     */
    PageResult<Demo03GradeDO> getDemo03GradePage(PageParam pageReqVO, Long studentId);

    /**
     * 建立學生班級
     *
     * @param demo03Grade 建立資訊
     * @return 編號
     */
    Long createDemo03Grade(@Valid Demo03GradeDO demo03Grade);

    /**
     * 更新學生班級
     *
     * @param demo03Grade 更新資訊
     */
    void updateDemo03Grade(@Valid Demo03GradeDO demo03Grade);

    /**
     * 刪除學生班級
     *
     * @param id 編號
     */
    void deleteDemo03Grade(Long id);

    /**
     * 批次刪除學生班級
     *
     * @param ids 編號
     */
    void deleteDemo03GradeList(List<Long> ids);

    /**
     * 獲得學生班級
     *
     * @param id 編號
     * @return 學生班級
     */
    Demo03GradeDO getDemo03Grade(Long id);

}