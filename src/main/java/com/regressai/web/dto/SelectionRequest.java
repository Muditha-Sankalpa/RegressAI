package com.regressai.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record SelectionRequest(
        @NotBlank String response,
        @NotEmpty List<String> candidates,
        Double alpha
) {
    public double alphaOrDefault() {
        return alpha == null ? 0.05 : alpha;
    }
}
