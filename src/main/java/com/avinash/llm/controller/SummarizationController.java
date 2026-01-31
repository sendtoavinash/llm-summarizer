package com.avinash.llm.controller;

import com.avinash.llm.model.SummaryRequest;
import com.avinash.llm.model.SummaryResponse;
import com.avinash.llm.service.OpenAIService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class SummarizationController {

    private final OpenAIService openAIService;

    @PostMapping("/summarize")
    public Mono<SummaryResponse> summarize(@Valid @RequestBody SummaryRequest request) {
        return openAIService.summarize(request.getText(), request.getMaxLength());
    }

    @GetMapping("/health")
    public Mono<String> health() {
        return Mono.just("OK");
    }
}
