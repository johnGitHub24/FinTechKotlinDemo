package com.fintech.demo.job.config

import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.SchedulingConfigurer
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler
import org.springframework.scheduling.config.ScheduledTaskRegistrar

/**
 * 【職責】啟用並設定 job-service 的排程執行緒池。
 * 【技巧】以 [SchedulingConfigurer] 自訂 [ThreadPoolTaskScheduler]，避免預設單執行緒卡住。
 * 【概念】排程與業務觸發分離：此處只管「何時跑」，真正取消在 RemoteJobTriggerService。
 */
@Configuration
@EnableScheduling
class SchedulingConfig : SchedulingConfigurer {

    override fun configureTasks(taskRegistrar: ScheduledTaskRegistrar) {
        val scheduler = ThreadPoolTaskScheduler()
        scheduler.poolSize = POOL_SIZE
        scheduler.setThreadNamePrefix("fintech-job-svc-")
        scheduler.initialize()
        taskRegistrar.setTaskScheduler(scheduler)
    }

    companion object {
        /** 【概念】兩條執行緒足夠讓多個 Job 不互相排隊，又不與業務服務搶資源。 */
        private const val POOL_SIZE = 2
    }
}
