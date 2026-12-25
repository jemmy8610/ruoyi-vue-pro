package cn.iocoder.yudao.module.system.service.dept;

import cn.iocoder.yudao.framework.common.enums.CommonStatusEnum;
import cn.iocoder.yudao.framework.common.pojo.PageResult;
import cn.iocoder.yudao.framework.common.util.collection.ArrayUtils;
import cn.iocoder.yudao.framework.test.core.ut.BaseDbUnitTest;
import cn.iocoder.yudao.module.system.controller.admin.dept.vo.post.PostPageReqVO;
import cn.iocoder.yudao.module.system.controller.admin.dept.vo.post.PostSaveReqVO;
import cn.iocoder.yudao.module.system.dal.dataobject.dept.PostDO;
import cn.iocoder.yudao.module.system.dal.mysql.dept.PostMapper;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;

import jakarta.annotation.Resource;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import static cn.hutool.core.util.RandomUtil.randomEle;
import static cn.iocoder.yudao.framework.common.util.object.ObjectUtils.cloneIgnoreId;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertPojoEquals;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static cn.iocoder.yudao.framework.test.core.util.RandomUtils.*;
import static cn.iocoder.yudao.module.system.enums.ErrorCodeConstants.*;
import static java.util.Collections.singletonList;
import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link PostServiceImpl} 的單元測試類
 *
 * @author niudehua
 */
@Import(PostServiceImpl.class)
public class PostServiceImplTest extends BaseDbUnitTest {

    @Resource
    private PostServiceImpl postService;

    @Resource
    private PostMapper postMapper;

    @Test
    public void testCreatePost_success() {
        // 準備引數
        PostSaveReqVO reqVO = randomPojo(PostSaveReqVO.class,
                o -> o.setStatus(randomEle(CommonStatusEnum.values()).getStatus()))
                .setId(null); // 防止 id 被設定
        // 呼叫
        Long postId = postService.createPost(reqVO);
        // 斷言
        assertNotNull(postId);
        // 驗證記錄的屬性是否正確
        PostDO post = postMapper.selectById(postId);
        assertPojoEquals(reqVO, post, "id");
    }

    @Test
    public void testUpdatePost_success() {
        // mock 資料
        PostDO postDO = randomPostDO();
        postMapper.insert(postDO);// @Sql: 先插入出一條存在的資料
        // 準備引數
        PostSaveReqVO reqVO = randomPojo(PostSaveReqVO.class, o -> {
            // 設定更新的 ID
            o.setId(postDO.getId());
            o.setStatus(randomEle(CommonStatusEnum.values()).getStatus());
        });

        // 呼叫
        postService.updatePost(reqVO);
        // 驗證是否更新正確
        PostDO post = postMapper.selectById(reqVO.getId());
        assertPojoEquals(reqVO, post);
    }

    @Test
    public void testDeletePost_success() {
        // mock 資料
        PostDO postDO = randomPostDO();
        postMapper.insert(postDO);
        // 準備引數
        Long id = postDO.getId();

        // 呼叫
        postService.deletePost(id);
        assertNull(postMapper.selectById(id));
    }

    @Test
    public void testValidatePost_notFoundForDelete() {
        // 準備引數
        Long id = randomLongId();

        // 呼叫, 並斷言異常
        assertServiceException(() -> postService.deletePost(id), POST_NOT_FOUND);
    }

    @Test
    public void testValidatePost_nameDuplicateForCreate() {
        // mock 資料
        PostDO postDO = randomPostDO();
        postMapper.insert(postDO);// @Sql: 先插入出一條存在的資料
        // 準備引數
        PostSaveReqVO reqVO = randomPojo(PostSaveReqVO.class,
            // 模擬 name 重複
            o -> o.setName(postDO.getName()));
        assertServiceException(() -> postService.createPost(reqVO), POST_NAME_DUPLICATE);
    }

    @Test
    public void testValidatePost_codeDuplicateForUpdate() {
        // mock 資料
        PostDO postDO = randomPostDO();
        postMapper.insert(postDO);
        // mock 資料：稍後模擬重複它的 code
        PostDO codePostDO = randomPostDO();
        postMapper.insert(codePostDO);
        // 準備引數
        PostSaveReqVO reqVO = randomPojo(PostSaveReqVO.class, o -> {
            // 設定更新的 ID
            o.setId(postDO.getId());
            // 模擬 code 重複
            o.setCode(codePostDO.getCode());
        });

        // 呼叫, 並斷言異常
        assertServiceException(() -> postService.updatePost(reqVO), POST_CODE_DUPLICATE);
    }

    @Test
    public void testGetPostPage() {
        // 準備引數
        PostPageReqVO reqVO = new PostPageReqVO();
        reqVO.setName("碼");
        reqVO.setStatus(CommonStatusEnum.ENABLE.getStatus());
        // mock 資料
        PostDO postDO = randomPojo(PostDO.class, o -> {
            o.setName("碼仔");
            o.setStatus(CommonStatusEnum.ENABLE.getStatus());
        });
        postMapper.insert(postDO);
        // 測試 name 不匹配
        postMapper.insert(cloneIgnoreId(postDO, o -> o.setName("程式設計師")));
        // 測試 status 不匹配
        postMapper.insert(cloneIgnoreId(postDO, o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus())));

        // 呼叫
        PageResult<PostDO> pageResult = postService.getPostPage(reqVO);
        // 斷言
        assertEquals(1, pageResult.getTotal());
        assertEquals(1, pageResult.getList().size());
        assertPojoEquals(postDO, pageResult.getList().get(0));
    }

    @Test
    public void testGetPostList() {
        // mock 資料
        PostDO postDO01 = randomPojo(PostDO.class);
        postMapper.insert(postDO01);
        // 測試 id 不匹配
        PostDO postDO02 = randomPojo(PostDO.class);
        postMapper.insert(postDO02);
        // 準備引數
        List<Long> ids = singletonList(postDO01.getId());

        // 呼叫
        List<PostDO> list = postService.getPostList(ids);
        // 斷言
        assertEquals(1, list.size());
        assertPojoEquals(postDO01, list.get(0));
    }

    @Test
    public void testGetPostList_idsAndStatus() {
        // mock 資料
        PostDO postDO01 = randomPojo(PostDO.class, o -> o.setStatus(CommonStatusEnum.ENABLE.getStatus()));
        postMapper.insert(postDO01);
        // 測試 status 不匹配
        PostDO postDO02 = randomPojo(PostDO.class, o -> o.setStatus(CommonStatusEnum.DISABLE.getStatus()));
        postMapper.insert(postDO02);
        // 準備引數
        List<Long> ids = Arrays.asList(postDO01.getId(), postDO02.getId());

        // 呼叫
        List<PostDO> list = postService.getPostList(ids, singletonList(CommonStatusEnum.ENABLE.getStatus()));
        // 斷言
        assertEquals(1, list.size());
        assertPojoEquals(postDO01, list.get(0));
    }

    @Test
    public void testGetPost() {
        // mock 資料
        PostDO dbPostDO = randomPostDO();
        postMapper.insert(dbPostDO);
        // 準備引數
        Long id = dbPostDO.getId();
        // 呼叫
        PostDO post = postService.getPost(id);
        // 斷言
        assertNotNull(post);
        assertPojoEquals(dbPostDO, post);
    }

    @Test
    public void testValidatePostList_success() {
        // mock 資料
        PostDO postDO = randomPostDO().setStatus(CommonStatusEnum.ENABLE.getStatus());
        postMapper.insert(postDO);
        // 準備引數
        List<Long> ids = singletonList(postDO.getId());

        // 呼叫，無需斷言
        postService.validatePostList(ids);
    }

    @Test
    public void testValidatePostList_notFound() {
        // 準備引數
        List<Long> ids = singletonList(randomLongId());

        // 呼叫, 並斷言異常
        assertServiceException(() -> postService.validatePostList(ids), POST_NOT_FOUND);
    }

    @Test
    public void testValidatePostList_notEnable() {
        // mock 資料
        PostDO postDO = randomPostDO().setStatus(CommonStatusEnum.DISABLE.getStatus());
        postMapper.insert(postDO);
        // 準備引數
        List<Long> ids = singletonList(postDO.getId());

        // 呼叫, 並斷言異常
        assertServiceException(() -> postService.validatePostList(ids), POST_NOT_ENABLE,
                postDO.getName());
    }

    @SafeVarargs
    private static PostDO randomPostDO(Consumer<PostDO>... consumers) {
        Consumer<PostDO> consumer = (o) -> {
            o.setStatus(randomCommonStatus()); // 保證 status 的範圍
        };
        return randomPojo(PostDO.class, ArrayUtils.append(consumer, consumers));
    }

}
