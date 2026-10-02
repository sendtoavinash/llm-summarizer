package com.avinash.llm.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Tunable knobs for the LLM integration. These directly control the
 * latency/cost tradeoff: {@code model}, {@code maxTokens} and
 * {@code temperature} bound spend and response time, while {@code mock}
 * lets the app run without calling (and paying for) the real API.
 */
@Data
@ConfigurationProperties(prefix = "openai")
public class OpenAIProperties {

    /** OpenAI API key. Falls back to a demo value so the app still boots. */
    private String apiKey = "demo-key";

    /** Base URL for the OpenAI-compatible chat completions API. */
    private String baseUrl = "https://api.openai.com/v1";

    /** Model name. Cheaper/faster models (e.g. gpt-4o-mini) reduce cost + latency. */
    private String model = "gpt-4o-mini";

    /** Upper bound on completion tokens — a hard cap on per-request cost. */
    private int maxTokens = 300;

    /** Low temperature keeps output deterministic and schema-friendly. */
    private double temperature = 0.2;

    /** Per-call timeout to prevent hanging on a slow model. */
    private Duration timeout = Duration.ofSeconds(15);

    /** Number of retries when the model returns malformed/hallucinated JSON. */
    private int maxRetries = 2;

    /**
     * When true, skip the real API and return a deterministic stub. Useful for
     * local dev and CI without an API key. Defaults to true when the key is the
     * demo placeholder (wired up in the service).
     */
    private boolean mock = false;
}
