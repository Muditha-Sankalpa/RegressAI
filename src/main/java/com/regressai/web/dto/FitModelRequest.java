package com.regressai.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record FitModelRequest(
        @NotBlank String response,
        @NotEmpty List<String> predictors
) {
}
