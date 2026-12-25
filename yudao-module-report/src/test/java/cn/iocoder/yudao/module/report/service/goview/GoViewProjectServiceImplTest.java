package cn.iocoder.yudao.module.report.service.goview;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageParam;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.report.controller.admin.goview.vo.project.GoViewProjectCreateReqVO;
import cn.iocoder.yudao.module.report.controller.admin.goview.vo.project.GoViewProjectUpdateReqVO;
import cn.iocoder.yudao.module.report.dal.dataobject.goview.GoViewProjectDO;
import cn.iocoder.yudao.module.report.dal.mysql.goview.GoViewProjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;

import jakarta.annotation.Resource;

import static cn.iocoder.yudao.framework.common.util.object.ObjectUtils.cloneIgnoreId;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.*;
import static cn.iocoder.yudao.module.report.enums.ErrorCodeConstants.GO_VIEW_PROJECT_NOT_EXISTS;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link GoViewProjectServiceImpl} 的單元測試類
 *
 * @author 芋道原始碼
 */
@Import(GoViewProjectServiceImpl.class)
public class GoViewProjectServiceImplTest extends BaseDbUnitTest {

    @Resource
    private GoViewProjectServiceImpl goViewProjectService;

    @Resource
    private GoViewProjectMapper goViewProjectMapper;

    @Test
    public void testCreateProject_success() {
        // 準備引數
        GoViewProjectCreateReqVO reqVO = randomPojo(GoViewProjectCreateReqVO.class);

        // 呼叫
        Long goViewProjectId = goViewProjectService.createProject(reqVO);
        // 斷言
        assertNotNull(goViewProjectId);
        // 驗證記錄的屬性是否正確
        GoViewProjectDO goViewProject = goViewProjectMapper.selectById(goViewProjectId);
        assertPojoEquals(reqVO, goViewProject);
        assertEquals(CommonStatusEnum.DISABLE.getStatus(), goViewProject.getStatus());
    }

    @Test
    public void testUpdateProject_success() {
        // mock 資料
        GoViewProjectDO dbGoViewProject = randomPojo(GoViewProjectDO.class);
        goViewProjectMapper.insert(dbGoViewProject);// @Sql: 先插入出一條存在的資料
        // 準備引數
        GoViewProjectUpdateReqVO reqVO = randomPojo(GoViewProjectUpdateReqVO.class, o -> {
            o.setId(dbGoViewProject.getId()); // 設定更新的 ID
            o.setStatus(randomCommonStatus());
        });

        // 呼叫
        goViewProjectService.updateProject(reqVO);
        // 驗證是否更新正確
        GoViewProjectDO goViewProject = goViewProjectMapper.selectById(reqVO.getId()); // 取得最新的
        assertPojoEquals(reqVO, goViewProject);
    }

    @Test
    public void testUpdateProject_notExists() {
        // 準備引數
        GoViewProjectUpdateReqVO reqVO = randomPojo(GoViewProjectUpdateReqVO.class);

        // 呼叫, 並斷言異常
        assertServiceException(() -> goViewProjectService.updateProject(reqVO), GO_VIEW_PROJECT_NOT_EXISTS);
    }

    @Test
    public void testDeleteProject_success() {
        // mock 資料
        GoViewProjectDO dbGoViewProject = randomPojo(GoViewProjectDO.class);
        goViewProjectMapper.insert(dbGoViewProject);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbGoViewProject.getId();

        // 呼叫
        goViewProjectService.deleteProject(id);
        // 驗證資料不存在了
        assertNull(goViewProjectMapper.selectById(id));
    }

    @Test
    public void testDeleteProject_notExists() {
        // 準備引數
        Long id = randomLongId();

        // 呼叫, 並斷言異常
        assertServiceException(() -> goViewProjectService.deleteProject(id), GO_VIEW_PROJECT_NOT_EXISTS);
    }

    @Test
    public void testGetProject() {
        // mock 資料
        GoViewProjectDO dbGoViewProject = randomPojo(GoViewProjectDO.class);
        goViewProjectMapper.insert(dbGoViewProject);// @Sql: 先插入出一條存在的資料
        // 準備引數
        Long id = dbGoViewProject.getId();

        // 呼叫
        GoViewProjectDO goViewProject = goViewProjectService.getProject(id);
        // 斷言
        assertPojoEquals(dbGoViewProject, goViewProject);
    }

    @Test
    public void testGetMyProjectPage() {
        // mock 資料
        GoViewProjectDO dbGoViewProject = randomPojo(GoViewProjectDO.class, o -> { // 等會查詢到
            o.setCreator("1");
        });
        goViewProjectMapper.insert(dbGoViewProject);
        // 測試 userId 不匹配
        goViewProjectMapper.insert(cloneIgnoreId(dbGoViewProject, o -> o.setCreator("2")));
        // 準備引數
        PageParam reqVO = new PageParam();
        Long userId = 1L;

        // 呼叫
        PageResult<GoViewProjectDO> pageResult = goViewProjectService.getMyProjectPage(reqVO, userId);
        // 斷言
        assertEquals(1, pageResult.getTotal());
        assertEquals(1, pageResult.getList().size());
        assertPojoEquals(dbGoViewProject, pageResult.getList().get(0));
    }

    @Test
    public void testGetMyProjectPage_userIdNull() {
        // mock 資料：creator 為字面量 "null"
        goViewProjectMapper.insert(randomPojo(GoViewProjectDO.class, o -> o.setCreator("null")));
        // 準備引數
        PageParam reqVO = new PageParam();

        // 呼叫
        PageResult<GoViewProjectDO> pageResult = goViewProjectService.getMyProjectPage(reqVO, null);
        // 斷言：null 按 SQL NULL 比較，不會匹配字面量 "null"
        assertEquals(0, pageResult.getTotal());
        assertTrue(pageResult.getList().isEmpty());
    }

}
