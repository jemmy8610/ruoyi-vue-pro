package cn.iocoder.yudao.framework.xss.core.clean;

/**
 * 對 html 文字中的有 Xss 風險的資料進行清理
 */
public interface XssCleaner {

    /**
     * 清理有 Xss 風險的文字
     *
     * @param html 原 html
     * @return 清理後的 html
     */
    String clean(String html);

}
