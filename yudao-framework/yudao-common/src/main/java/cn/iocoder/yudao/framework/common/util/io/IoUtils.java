package cn.iocoder.yudao.framework.common.util.io;

import cn.hutool.core.io.IORuntimeException;
import cn.hutool.core.io.IoUtil;
import cn.hutool.core.util.StrUtil;

import java.io.InputStream;

/**
 * IO 工具類，用於 {@link cn.hutool.core.io.IoUtil} 缺失的方法
 *
 * @author 芋道原始碼
 */
public class IoUtils {

    /**
     * 從流中讀取 UTF8 編碼的內容
     *
     * @param in 輸入流
     * @param isClose 是否關閉
     * @return 內容
     * @throws IORuntimeException IO 異常
     */
    public static String readUtf8(InputStream in, boolean isClose) throws IORuntimeException {
        return StrUtil.utf8Str(IoUtil.read(in, isClose));
    }

}
