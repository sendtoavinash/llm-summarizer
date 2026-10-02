package com.avinash.llm.service;

import com.avinash.llm.config.AppConfig;
import com.avinash.llm.config.OpenAIProperties;
import com.avinash.llm.model.Sentiment;
import com.avinash.llm.model.SummaryResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OpenAIServiceTest {

    private static final String VALID_JSON =
            "{\"summary\": \"ok\", \"sentiment\": \"NEUTRAL\", \"keywords\": [\"a\", \"b\", \"c\"]}";
    private static final String INVALID_JSON = "I cannot produce JSON right now.";

    private CacheManager cacheManager;
    private OpenAIProperties props;
    private SummaryResponseValidator validator;

    @BeforeEach
    void setUp() {
        cacheManager = new ConcurrentMapCacheManager(AppConfig.SUMMARY_CACHE);
        props = new OpenAIProperties();
        props.setMaxRetries(2);
        props.setTimeout(Duration.ofSeconds(5));
        validator = new SummaryResponseValidator(new ObjectMapper());
    }

    /** Test double that returns a scripted sequence of raw LLM outputs. */
    private OpenAIService serviceReturning(AtomicInteger callCount, List<String> scriptedOutputs) {
        PromptTemplateService prompt = new PromptTemplateService() {
            @Override
            public String build(String text, int maxLength) {
                return "prompt:" + text;
            }
        };
        return new OpenAIService(null, props, prompt, validator, cacheManager) {
            @Override
            protected Duration retryBackoff() {
                return Duration.ofMillis(1);
            }

            @Override
            protected Mono<String> callLLM(String p) {
                // defer so each (re)subscription advances the scripted sequence,
                // mirroring how retryWhen re-subscribes to the source.
                return Mono.defer(() -> {
                    int idx = callCount.getAndIncrement();
                    String out = scriptedOutputs.get(Math.min(idx, scriptedOutputs.size() - 1));
                    return Mono.just(out);
                });
            }
        };
    }

    @Test
    void returnsValidatedResponseOnFirstTry() {
        AtomicInteger calls = new AtomicInteger();
        OpenAIService service = serviceReturning(calls, List.of(VALID_JSON));

        StepVerifier.create(service.summarize("hello world", 100))
                .assertNext(r -> {
                    assertEquals("ok", r.getSummary());
                    assertEquals(Sentiment.NEUTRAL, r.getSentiment());
                    assertEquals(3, r.getKeywords().size());
                })
                .verifyComplete();

        assertEquals(1, calls.get());
    }

    @Test
    void retriesOnHallucinatedOutputThenSucceeds() {
        AtomicInteger calls = new AtomicInteger();
        // First response is not schema-valid (hallucination), second is valid.
        OpenAIService service = serviceReturning(calls, List.of(INVALID_JSON, VALID_JSON));

        StepVerifier.create(service.summarize("retry me", 100))
                .assertNext(r -> assertEquals("ok", r.getSummary()))
                .verifyComplete();

        // 1 initial call + 1 retry = 2 total.
        assertEquals(2, calls.get());
    }

    @Test
    void failsAfterExhaustingRetriesOnPersistentHallucination() {
        AtomicInteger calls = new AtomicInteger();
        OpenAIService service = serviceReturning(calls, List.of(INVALID_JSON));

        StepVerifier.create(service.summarize("always bad", 100))
                .expectError()
                .verify();

        // 1 initial + 2 retries = 3 attempts.
        assertEquals(3, calls.get());
    }

    @Test
    void cachesIdenticalRequests() {
        AtomicInteger calls = new AtomicInteger();
        OpenAIService service = serviceReturning(calls, List.of(VALID_JSON));

        StepVerifier.create(service.summarize("cache me", 100))
                .assertNext(r -> assertEquals("ok", r.getSummary()))
                .verifyComplete();

        // Second identical call should hit the cache and not call the LLM again.
        StepVerifier.create(service.summarize("cache me", 100))
                .assertNext(r -> assertEquals("ok", r.getSummary()))
                .verifyComplete();

        assertEquals(1, calls.get());
    }

    @Test
    void differentMaxLengthIsNotCachedTogether() {
        AtomicInteger calls = new AtomicInteger();
        OpenAIService service = serviceReturning(calls, List.of(VALID_JSON));

        StepVerifier.create(service.summarize("same text", 100)).expectNextCount(1).verifyComplete();
        StepVerifier.create(service.summarize("same text", 200)).expectNextCount(1).verifyComplete();

        // Distinct cache keys -> two separate LLM calls.
        assertEquals(2, calls.get());
    }
}
