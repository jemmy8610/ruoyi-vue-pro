package cn.iocoder.yudao.framework.quartz.core.handler;

/**
 * 任務處理器
 *
 * @author 芋道原始碼
 */
public interface JobHandler {

    /**
     * 執行任務
     *
     * @param param 引數
     * @return 結果
     * @throws Exception 異常
     */
    String execute(String param) throws Exception;

}
