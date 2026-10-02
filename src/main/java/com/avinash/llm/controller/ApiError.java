package com.avinash.llm.controller;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.Instant;

/** Uniform error payload returned to clients. */
@Data
@AllArgsConstructor
public class ApiError {
    private int status;
    private String error;
    private String message;
    private Instant timestamp;
}
