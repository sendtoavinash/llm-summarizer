package com.avinash.llm.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;

/**
 * Application wiring: the OpenAI {@link WebClient}, an in-memory Caffeine cache
 * for identical requests (latency + cost win), and configuration properties.
 */
@Configuration
@EnableCaching
@EnableConfigurationProperties(OpenAIProperties.class)
public class AppConfig {

    public static final String SUMMARY_CACHE = "summaries";

    @Bean
    public WebClient openAiWebClient(WebClient.Builder builder, OpenAIProperties props) {
        return builder
                .baseUrl(props.getBaseUrl())
                .defaultHeader("Authorization", "Bearer " + props.getApiKey())
                .defaultHeader("Content-Type", "application/json")
                .build();
    }

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager(SUMMARY_CACHE);
        manager.setCaffeine(Caffeine.newBuilder()
                .maximumSize(1_000)
                .expireAfterWrite(Duration.ofHours(1)));
        return manager;
    }
}
