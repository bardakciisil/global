package com.producing.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableScheduling
public class AsyncConfig {

    /** Few threads: PDF parsing is memory heavy. Extra uploads wait in the queue. */
    @Bean
    public ThreadPoolTaskExecutor ingestionExecutor() {
        return executor("ingest-", 2);
    }

    /** One thread per answer being streamed. */
    @Bean
    public ThreadPoolTaskExecutor chatExecutor() {
        return executor("chat-", 16);
    }

    private ThreadPoolTaskExecutor executor(String prefix, int threads) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix(prefix);
        executor.setCorePoolSize(threads);
        executor.setMaxPoolSize(threads);
        executor.setAllowCoreThreadTimeOut(true);
        return executor;
    }

}
