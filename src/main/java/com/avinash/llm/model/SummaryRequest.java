package com.avinash.llm.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Client request. The {@code text} size cap is a first line of cost control:
 * oversized inputs are rejected before any token is spent. {@code maxLength}
 * is the target summary length in words.
 */
@Data
public class SummaryRequest {

    @NotBlank(message = "Text cannot be empty")
    @Size(max = 5000, message = "Text must be at most 5000 characters")
    private String text;

    @Min(value = 50, message = "maxLength must be at least 50 words")
    @Max(value = 500, message = "maxLength must be at most 500 words")
    private int maxLength = 100;
}
