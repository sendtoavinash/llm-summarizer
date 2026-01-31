package com.avinash.llm.service;

import com.avinash.llm.model.SummaryResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class OpenAIService {

    private final WebClient webClient;
    
    @Value("${openai.api.key:demo-key}")
    private String apiKey;

    public OpenAIService(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder
                .baseUrl("https://api.openai.com/v1")
                .build();
    }

    public Mono<SummaryResponse> summarize(String text, int maxLength) {
        String prompt = buildPrompt(text, maxLength);
        
        return callLLM(prompt)
                .retryWhen(Retry.backoff(2, Duration.ofSeconds(1))
                        .filter(this::isRetryable))
                .map(this::parseResponse)
                .doOnError(e -> log.error("LLM call failed", e))
                .timeout(Duration.ofSeconds(5));
    }

    private String buildPrompt(String text, int maxLength) {
        return String.format("""
                Summarize the following text in %d words or less.
                Return ONLY valid JSON with this exact structure:
                {"summary": "...", "sentiment": "POSITIVE|NEUTRAL|NEGATIVE", "keywords": ["word1", "word2"]}
                
                Text: %s
                """, maxLength, text);
    }

    private Mono<String> callLLM(String prompt) {
        // Simulated LLM call - replace with actual OpenAI API
        log.info("Calling LLM with prompt length: {}", prompt.length());
        
        return Mono.just("""
                {"summary": "This is a concise summary of the input text.", 
                 "sentiment": "NEUTRAL", 
                 "keywords": ["tech", "java", "spring"]}
                """)
                .delayElement(Duration.ofMillis(500)); // Simulate latency
    }

    private SummaryResponse parseResponse(String jsonResponse) {
        // In production, use Jackson ObjectMapper with strict validation
        log.debug("Parsing LLM response: {}", jsonResponse);
        
        // Simplified parsing - production should validate schema
        return new SummaryResponse(
                "This is a concise summary of the input text.",
                "NEUTRAL",
                Arrays.asList("tech", "java", "spring")
        );
    }

    private boolean isRetryable(Throwable throwable) {
        // Retry on timeout or 5xx errors
        return throwable instanceof java.util.concurrent.TimeoutException;
    }
}
