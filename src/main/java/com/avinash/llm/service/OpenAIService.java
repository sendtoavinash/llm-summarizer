package com.avinash.llm.service;

import com.avinash.llm.config.AppConfig;
import com.avinash.llm.config.OpenAIProperties;
import com.avinash.llm.model.SummaryResponse;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * LLM integration for summarization.
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Build the few-shot prompt and call the OpenAI chat completions API
 *       (or a deterministic mock when configured / no key present).</li>
 *   <li>Strictly validate the model output against the JSON schema.</li>
 *   <li>Retry with backoff when the model hallucinates malformed JSON, or on
 *       transient timeouts / 5xx / 429 responses.</li>
 *   <li>Cache identical requests to cut latency and cost.</li>
 * </ul>
 */
@Service
@Slf4j
public class OpenAIService {

    private final WebClient webClient;
    private final OpenAIProperties props;
    private final PromptTemplateService promptTemplateService;
    private final SummaryResponseValidator validator;
    private final CacheManager cacheManager;
    private final boolean mockMode;

    public OpenAIService(WebClient openAiWebClient,
                         OpenAIProperties props,
                         PromptTemplateService promptTemplateService,
                         SummaryResponseValidator validator,
                         CacheManager cacheManager) {
        this.webClient = openAiWebClient;
        this.props = props;
        this.promptTemplateService = promptTemplateService;
        this.validator = validator;
        this.cacheManager = cacheManager;
        // Auto-enable mock when explicitly requested or when no real key is set.
        this.mockMode = props.isMock() || "demo-key".equals(props.getApiKey());
        if (mockMode) {
            log.warn("OpenAIService running in MOCK mode (no real API calls will be made)");
        }
    }

    /**
     * Summarize {@code text}. Identical (text, maxLength) requests are served
     * from an in-memory cache to save latency and cost.
     *
     * <p>Note: Spring's {@code @Cacheable} does not support reactive return
     * types, so caching is handled explicitly on the resolved value inside the
     * reactive pipeline.
     */
    public Mono<SummaryResponse> summarize(String text, int maxLength) {
        String cacheKey = text.hashCode() + "-" + maxLength;
        Cache cache = cacheManager.getCache(AppConfig.SUMMARY_CACHE);

        if (cache != null) {
            SummaryResponse cached = cache.get(cacheKey, SummaryResponse.class);
            if (cached != null) {
                log.debug("Cache hit for key {}", cacheKey);
                return Mono.just(cached);
            }
        }

        String prompt = promptTemplateService.build(text, maxLength);

        return callLLM(prompt)
                .map(validator::validate)
                .retryWhen(Retry.backoff(props.getMaxRetries(), retryBackoff())
                        .filter(this::isRetryable)
                        .doBeforeRetry(sig -> log.warn("Retrying LLM call (attempt {}) due to: {}",
                                sig.totalRetries() + 1, sig.failure().getMessage())))
                .timeout(props.getTimeout())
                .doOnNext(result -> {
                    if (cache != null) {
                        cache.put(cacheKey, result);
                    }
                })
                .doOnError(e -> log.error("Summarization failed after retries: {}", e.getMessage()));
    }

    /** Base backoff between retries. Overridable so tests can run without waiting. */
    protected java.time.Duration retryBackoff() {
        return java.time.Duration.ofSeconds(1);
    }

    /**
     * Returns the raw model output for the given prompt. Package-private and
     * non-final so tests can substitute a controlled sequence of responses.
     */
    protected Mono<String> callLLM(String prompt) {
        if (mockMode) {
            return mockResponse(prompt);
        }

        Map<String, Object> body = Map.of(
                "model", props.getModel(),
                "max_tokens", props.getMaxTokens(),
                "temperature", props.getTemperature(),
                "messages", List.of(
                        Map.of("role", "system",
                                "content", "You return only valid JSON matching the requested schema."),
                        Map.of("role", "user", "content", prompt)
                )
        );

        return webClient.post()
                .uri("/chat/completions")
                .bodyValue(body)
                .retrieve()
                .bodyToMono(JsonNode.class)
                .map(this::extractContent);
    }

    private String extractContent(JsonNode response) {
        JsonNode content = response
                .path("choices").path(0).path("message").path("content");
        if (content.isMissingNode() || !content.isTextual()) {
            throw new SchemaValidationException("Unexpected OpenAI response envelope");
        }
        return content.asText();
    }

    private Mono<String> mockResponse(String prompt) {
        log.info("[MOCK] LLM call, prompt length: {}", prompt.length());
        String json = """
                {"summary": "This is a concise, schema-valid summary of the provided text.",
                 "sentiment": "NEUTRAL",
                 "keywords": ["mock", "summary", "demo"]}
                """;
        return Mono.just(json).delayElement(java.time.Duration.ofMillis(200));
    }

    /**
     * Retry on hallucinated/malformed output ({@link SchemaValidationException})
     * and on transient failures: timeouts, 5xx, and 429 rate limits.
     */
    private boolean isRetryable(Throwable t) {
        if (t instanceof SchemaValidationException || t instanceof TimeoutException) {
            return true;
        }
        if (t instanceof WebClientResponseException wcre) {
            HttpStatusCode status = wcre.getStatusCode();
            return status.is5xxServerError() || status.value() == 429;
        }
        return false;
    }
}
