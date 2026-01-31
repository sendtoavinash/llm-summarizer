package com.avinash.llm.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SummaryResponse {
    private String summary;
    private String sentiment;
    private List<String> keywords;
}
