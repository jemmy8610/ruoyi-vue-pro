package cn.iocoder.yudao.module.report.framework.jmreport.core.service;

import com.alibaba.fastjson.JSONObject;
import org.jeecg.modules.jmreport.ai.service.IJimuAiAssistantService;
import org.jeecg.modules.jmreport.common.expetion.JimuReportException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

/**
 * {@link IJimuAiAssistantService} 的「未配置」實現，用於積木報表內建 AI 助手不可用的場景
 *
 * 行為與積木自帶實現在未配置 AI 時一致：{@link #isConfigured()} 返回 false，呼叫 AI 的方法丟擲 {@link JimuReportException}。
 * 普通報表、大屏不依賴它，不受影響。
 *
 * @author 芋道原始碼
 */
public class JmReportAiAssistantDisabledServiceImpl implements IJimuAiAssistantService {

    static final String DISABLED_MESSAGE = "積木報表內建 AI 助手不可用：它依賴的 Spring AI 1.x 與目前專案的 Spring AI 版本不相容";

    @Override
    public boolean isConfigured() {
        return false;
    }

    @Override
    public JSONObject callAiService(String type, String content, String ddl, String extra) {
        throw new JimuReportException(DISABLED_MESSAGE);
    }

    @Override
    public String callAi(String systemText, String userText) {
        throw new JimuReportException(DISABLED_MESSAGE);
    }

    @Override
    public SseEmitter routeStream(String type, Map<String, Object> params) {
        throw new JimuReportException(DISABLED_MESSAGE);
    }

}
