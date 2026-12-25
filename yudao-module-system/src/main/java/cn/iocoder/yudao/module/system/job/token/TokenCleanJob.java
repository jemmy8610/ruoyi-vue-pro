package cn.iocoder.yudao.module.system.job.token;

import cn.iocoder.yudao.framework.quartz.core.handler.JobHandler;
import cn.iocoder.yudao.framework.tenant.core.aop.TenantIgnore;
import cn.iocoder.yudao.module.system.service.oauth2.OAuth2TokenService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 物理刪除過期 N 天的權杖的 Job
 *
 * @author preschooler
 */
@Component
@Slf4j
public class TokenCleanJob implements JobHandler {

    @Resource
    private OAuth2TokenService oauth2TokenService;

    /**
     * 清理過期（14）天的權杖
     */
    private static final Integer JOB_CLEAN_RETAIN_DAY = 14;

    /**
     * 每次刪除間隔的條數，如果值太高可能會造成資料庫的壓力過大
     */
    private static final Integer DELETE_LIMIT = 100;

    @Override
    @TenantIgnore
    public String execute(String param) {
        Integer refreshCount = oauth2TokenService.cleanRefreshToken(JOB_CLEAN_RETAIN_DAY, DELETE_LIMIT);
        log.info("[execute][定時執行清理重新整理權杖數量 ({}) 個]", refreshCount);
        Integer accessCount = oauth2TokenService.cleanAccessToken(JOB_CLEAN_RETAIN_DAY, DELETE_LIMIT);
        log.info("[execute][定時執行清理訪問權杖數量 ({}) 個]", accessCount);
        return String.format("定時執行清理重新整理權杖數量 %s 個，訪問權杖數量 %s 個", refreshCount, accessCount);
    }

}
