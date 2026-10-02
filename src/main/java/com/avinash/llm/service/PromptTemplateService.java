package com.avinash.llm.service;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Loads the few-shot summarization prompt template from the classpath and
 * fills in the {text} and {maxLength} placeholders. Centralising the prompt
 * keeps hallucination-reducing few-shot examples in one editable place.
 */
@Service
@Slf4j
public class PromptTemplateService {

    private static final String TEMPLATE_PATH = "prompt/summarization_prompt.st";

    private String template;

    @PostConstruct
    void load() {
        try {
            ClassPathResource resource = new ClassPathResource(TEMPLATE_PATH);
            this.template = StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
            log.info("Loaded prompt template from {}", TEMPLATE_PATH);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load prompt template: " + TEMPLATE_PATH, e);
        }
    }

    public String build(String text, int maxLength) {
        return template
                .replace("{maxLength}", String.valueOf(maxLength))
                .replace("{text}", text);
    }
}
