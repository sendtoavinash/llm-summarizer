package com.avinash.llm.service;

import com.avinash.llm.model.Sentiment;
import com.avinash.llm.model.SummaryResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Strictly validates raw LLM output against the summary JSON schema.
 *
 * <p>LLMs frequently "hallucinate" by wrapping JSON in prose, emitting markdown
 * code fences, using an invalid sentiment label, or omitting fields. This
 * validator extracts the JSON object, parses it strictly, and enforces every
 * field constraint. Any violation throws {@link SchemaValidationException},
 * which the service layer uses as the trigger to retry the model call.
 */
@Component
@Slf4j
public class SummaryResponseValidator {

    private static final int MIN_KEYWORDS = 3;
    private static final int MAX_KEYWORDS = 5;

    private final ObjectMapper objectMapper;

    public SummaryResponseValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Parse and validate the raw model output.
     *
     * @param rawOutput the exact text returned by the LLM
     * @return a validated {@link SummaryResponse}
     * @throws SchemaValidationException if the output violates the schema
     */
    public SummaryResponse validate(String rawOutput) {
        if (rawOutput == null || rawOutput.isBlank()) {
            throw new SchemaValidationException("LLM returned empty output");
        }

        String json = extractJsonObject(rawOutput);

        JsonNode root;
        try {
            root = objectMapper.readTree(json);
        } catch (JsonProcessingException e) {
            throw new SchemaValidationException("LLM output is not valid JSON: " + preview(rawOutput), e);
        }

        if (!root.isObject()) {
            throw new SchemaValidationException("LLM output is not a JSON object: " + preview(rawOutput));
        }

        String summary = requireText(root, "summary");
        Sentiment sentiment = requireSentiment(root);
        List<String> keywords = requireKeywords(root);

        return new SummaryResponse(summary, sentiment, keywords);
    }

    private String requireText(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull() || !node.isTextual() || node.asText().isBlank()) {
            throw new SchemaValidationException("Missing or invalid '" + field + "' field");
        }
        return node.asText().trim();
    }

    private Sentiment requireSentiment(JsonNode root) {
        JsonNode node = root.get("sentiment");
        if (node == null || node.isNull() || !node.isTextual()) {
            throw new SchemaValidationException("Missing or invalid 'sentiment' field");
        }
        String value = node.asText().trim().toUpperCase();
        try {
            return Sentiment.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new SchemaValidationException(
                    "'sentiment' must be one of POSITIVE, NEUTRAL, NEGATIVE but was: " + node.asText());
        }
    }

    private List<String> requireKeywords(JsonNode root) {
        JsonNode node = root.get("keywords");
        if (node == null || node.isNull() || !node.isArray()) {
            throw new SchemaValidationException("Missing or invalid 'keywords' field (must be a JSON array)");
        }
        List<String> keywords = new ArrayList<>();
        for (JsonNode element : node) {
            if (!element.isTextual() || element.asText().isBlank()) {
                throw new SchemaValidationException("'keywords' must contain only non-empty strings");
            }
            keywords.add(element.asText().trim());
        }
        if (keywords.size() < MIN_KEYWORDS || keywords.size() > MAX_KEYWORDS) {
            throw new SchemaValidationException(
                    "'keywords' must have between " + MIN_KEYWORDS + " and " + MAX_KEYWORDS
                            + " entries but had " + keywords.size());
        }
        return keywords;
    }

    /**
     * Pull the first balanced JSON object out of arbitrary model text. Handles
     * markdown fences and leading/trailing prose that the model sometimes adds.
     */
    private String extractJsonObject(String raw) {
        String cleaned = raw.replace("```json", "").replace("```", "").trim();
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start < 0 || end < 0 || end <= start) {
            throw new SchemaValidationException("No JSON object found in LLM output: " + preview(raw));
        }
        return cleaned.substring(start, end + 1);
    }

    private String preview(String text) {
        String single = text.replaceAll("\\s+", " ").trim();
        return single.length() > 200 ? single.substring(0, 200) + "..." : single;
    }
}
