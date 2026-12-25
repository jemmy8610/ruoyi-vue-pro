package cn.iocoder.yudao.framework.quartz.config;

import cn.iocoder.yudao.framework.quartz.core.scheduler.SchedulerManager;
import lombok.extern.slf4j.Slf4j;
import org.quartz.Scheduler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.Optional;

/**
 * 排程任務 Configuration
 */
@AutoConfiguration
@EnableScheduling // 開啟 Spring 自帶的排程任務
@Slf4j
public class YudaoQuartzAutoConfiguration {

    @Bean
    public SchedulerManager schedulerManager(Optional<Scheduler> scheduler) {
        if (!scheduler.isPresent()) {
            log.info("[排程任務 - 已禁用][參考 https://doc.iocoder.cn/job/ 開啟]");
            return new SchedulerManager(null);
        }
        return new SchedulerManager(scheduler.get());
    }

}
