package com.avinash.llm.model;

/**
 * Allowed sentiment values. Any value outside this set from the LLM is
 * treated as a schema violation (hallucination) and triggers a retry.
 */
public enum Sentiment {
    POSITIVE,
    NEUTRAL,
    NEGATIVE
}
