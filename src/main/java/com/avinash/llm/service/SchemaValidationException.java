package com.avinash.llm.service;

/**
 * Raised when the raw LLM output does not conform to the expected JSON schema
 * (not valid JSON, missing fields, wrong types, bad enum value, or keyword
 * count out of range). This is the signal used to retry against a hallucinated
 * or malformed model response.
 */
public class SchemaValidationException extends RuntimeException {
    public SchemaValidationException(String message) {
        super(message);
    }

    public SchemaValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
