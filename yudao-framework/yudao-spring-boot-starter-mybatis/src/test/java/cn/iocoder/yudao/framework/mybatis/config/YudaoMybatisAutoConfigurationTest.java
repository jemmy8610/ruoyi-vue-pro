package cn.iocoder.yudao.framework.mybatis.config;

import cn.iocoder.yudao.framework.mybatis.core.interceptor.ForUpdateInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

// TODO @AI：這種單測可以去掉吧。
/**
 * {@link YudaoMybatisAutoConfiguration} 的單元測試
 *
 * @author 芋道原始碼
 */
public class YudaoMybatisAutoConfigurationTest {

    @Test
    public void testMybatisPlusInterceptor_order() {
        List<InnerInterceptor> inners = new YudaoMybatisAutoConfiguration().mybatisPlusInterceptor().getInterceptors();

        // 分頁 → 樂觀鎖 → ForUpdate：各註冊一次，ForUpdate 必須是最後一個
        assertEquals(3, inners.size());
        assertInstanceOf(PaginationInnerInterceptor.class, inners.get(0));
        assertInstanceOf(OptimisticLockerInnerInterceptor.class, inners.get(1));
        assertInstanceOf(ForUpdateInnerInterceptor.class, inners.get(2));
    }

}
