package cn.iocoder.yudao.framework.datapermission.core.aop;

import cn.iocoder.yudao.framework.datapermission.core.annotation.DataPermission;
import com.alibaba.ttl.TtlRunnable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static java.util.Collections.singletonList;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * {@link DataPermissionContextHolder} 的單元測試
 *
 * @author 芋道原始碼
 */
class DataPermissionContextHolderTest {

    private static final long TIMEOUT_SECONDS = 5;

    private static final DataPermission ENABLE = EnableClass.class.getAnnotation(DataPermission.class);
    private static final DataPermission DISABLE = DisableClass.class.getAnnotation(DataPermission.class);

    @BeforeEach
    public void setUp() {
        DataPermissionContextHolder.clear();
    }

    @Test
    public void testGet() {
        // mock 方法
        DataPermission dataPermission01 = mock(DataPermission.class);
        DataPermissionContextHolder.add(dataPermission01);
        DataPermission dataPermission02 = mock(DataPermission.class);
        DataPermissionContextHolder.add(dataPermission02);

        // 呼叫
        DataPermission result = DataPermissionContextHolder.get();
        // 斷言
        assertSame(result, dataPermission02);
    }

    @Test
    public void testPush() {
        // 呼叫
        DataPermission dataPermission01 = mock(DataPermission.class);
        DataPermissionContextHolder.add(dataPermission01);
        DataPermission dataPermission02 = mock(DataPermission.class);
        DataPermissionContextHolder.add(dataPermission02);
        // 斷言
        DataPermission first = DataPermissionContextHolder.getAll().get(0);
        DataPermission second = DataPermissionContextHolder.getAll().get(1);
        assertSame(dataPermission01, first);
        assertSame(dataPermission02, second);
    }

    @Test
    public void testRemove() {
        // mock 方法
        DataPermission dataPermission01 = mock(DataPermission.class);
        DataPermissionContextHolder.add(dataPermission01);
        DataPermission dataPermission02 = mock(DataPermission.class);
        DataPermissionContextHolder.add(dataPermission02);

        // 呼叫
        DataPermission result = DataPermissionContextHolder.remove();
        // 斷言
        assertSame(result, dataPermission02);
        assertEquals(1, DataPermissionContextHolder.getAll().size());
    }

    @Test
    public void testTtlRunnable_preStartedExecutor() throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try {
            // 準備引數：預啟動執行緒池的執行緒，此時父執行緒還沒有 DataPermission，不會透過 InheritableThreadLocal 繼承
            executor.submit(() -> {}).get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            DataPermissionContextHolder.add(ENABLE);
            AtomicReference<List<DataPermission>> childStack = new AtomicReference<>();

            // 呼叫：子任務入棧 enable = false 後暫停
            Future<?> future = executor.submit(TtlRunnable.get(() -> {
                DataPermissionContextHolder.add(DISABLE);
                childStack.set(DataPermissionContextHolder.getAll());
                entered.countDown();
                try {
                    await(release);
                } finally {
                    DataPermissionContextHolder.remove();
                }
            }));
            await(entered);
            // 斷言：子任務繼承父執行緒的 DataPermission，但父執行緒不受子任務入棧影響
            assertNotSame(DataPermissionContextHolder.getAll(), childStack.get());
            assertEquals(Arrays.asList(ENABLE, DISABLE), childStack.get());
            assertEquals(singletonList(ENABLE), DataPermissionContextHolder.getAll());
            assertTrue(DataPermissionContextHolder.get().enable());

            // 呼叫：子任務出棧並結束
            release.countDown();
            future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            // 斷言：父執行緒不受子任務出棧影響
            assertEquals(singletonList(ENABLE), DataPermissionContextHolder.getAll());
            // 斷言：執行緒池的執行緒，執行完後恢復為原上下文
            assertNull(executor.submit((Callable<DataPermission>) DataPermissionContextHolder::get)
                    .get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    public void testTtlRunnable_captureSnapshot() throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            // 準備引數：預啟動執行緒池的執行緒
            executor.submit(() -> {}).get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            DataPermissionContextHolder.add(ENABLE);
            AtomicReference<List<DataPermission>> childValues = new AtomicReference<>();
            Runnable task = TtlRunnable.get(() -> childValues.set(new ArrayList<>(DataPermissionContextHolder.getAll())));

            // 呼叫：捕獲後，父執行緒巢狀入棧，再執行子任務
            DataPermissionContextHolder.add(DISABLE);
            executor.submit(task).get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            // 斷言：子任務使用捕獲時的 DataPermission，不受父執行緒後續入棧影響
            assertEquals(singletonList(ENABLE), childValues.get());

            // 呼叫 + 斷言：父執行緒巢狀出棧，出棧至空後清理上下文
            assertSame(DISABLE, DataPermissionContextHolder.remove());
            assertSame(ENABLE, DataPermissionContextHolder.remove());
            assertTrue(DataPermissionContextHolder.getAll().isEmpty());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    public void testChildThread() throws Exception {
        // 準備引數
        DataPermissionContextHolder.add(ENABLE);
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicReference<List<DataPermission>> childStack = new AtomicReference<>();
        FutureTask<Void> task = new FutureTask<>(() -> {
            // 斷言：直接建立的子執行緒，不繼承父執行緒的 DataPermission，即預設開啟資料許可權
            assertNull(DataPermissionContextHolder.get());
            DataPermissionContextHolder.add(DISABLE);
            childStack.set(DataPermissionContextHolder.getAll());
            entered.countDown();
            await(release);
            // 出棧至空，清理子執行緒的上下文
            assertSame(DISABLE, DataPermissionContextHolder.remove());
            assertNull(DataPermissionContextHolder.get());
            return null;
        });

        // 呼叫：直接建立子執行緒，子執行緒入棧 enable = false 後暫停
        new Thread(task).start();
        try {
            await(entered);
            // 斷言：父執行緒不受子執行緒入棧影響
            assertNotSame(DataPermissionContextHolder.getAll(), childStack.get());
            assertEquals(singletonList(ENABLE), DataPermissionContextHolder.getAll());
            assertTrue(DataPermissionContextHolder.get().enable());
        } finally {
            release.countDown();
        }
        task.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        // 斷言：父執行緒不受子執行緒出棧、清理影響
        assertEquals(singletonList(ENABLE), DataPermissionContextHolder.getAll());
        assertTrue(DataPermissionContextHolder.get().enable());
    }

    @Test
    public void testUnmanagedWorker_notRetainParent() throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            // 準備引數：在 enable = false 的作用域內，懶建立執行緒池的執行緒，且任務沒有使用 TtlRunnable 包裝
            DataPermissionContextHolder.add(DISABLE);
            assertNull(executor.submit((Callable<DataPermission>) DataPermissionContextHolder::get)
                    .get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
            // 呼叫：父執行緒退出作用域
            assertSame(DISABLE, DataPermissionContextHolder.remove());

            // 斷言：執行緒池的執行緒，沒有永久保留建立時的 enable = false，仍為預設開啟資料許可權
            assertNull(executor.submit((Callable<DataPermission>) DataPermissionContextHolder::get)
                    .get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @DataPermission
    private static class EnableClass {
    }

    @DataPermission(enable = false)
    private static class DisableClass {
    }

}
