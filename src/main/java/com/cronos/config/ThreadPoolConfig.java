package com.cronos.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
public class ThreadPoolConfig {

    @Value("${cronos.worker.thread-pool-size:10}")
    private int corePoolSize;

    @Value("${cronos.worker.thread-pool-max-size:20}")
    private int maxPoolSize;

    @Value("${cronos.worker.queue-capacity:100}")
    private int queueCapacity;

    /**
     * Dedicated thread pool for executing scheduled jobs.
     * Uses a bounded queue to apply back-pressure when all workers are busy.
     */
    @Bean(name = "jobExecutorPool")
    public Executor jobExecutorPool() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix("cronos-worker-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
