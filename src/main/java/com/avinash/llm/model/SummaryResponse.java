package com.avinash.llm.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Structured, schema-validated summary returned to the client.
 * {@code sentiment} is a strict enum so any out-of-vocabulary value produced
 * by the LLM is rejected during parsing.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class SummaryResponse {
    private String summary;
    private Sentiment sentiment;
    private List<String> keywords;
}
