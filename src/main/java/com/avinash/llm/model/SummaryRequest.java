package com.avinash.llm.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SummaryRequest {
    @NotBlank(message = "Text cannot be empty")
    private String text;
    
    @Min(50)
    @Max(500)
    private int maxLength = 100;
}
