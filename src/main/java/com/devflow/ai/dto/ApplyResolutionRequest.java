package com.devflow.ai.dto;

import jakarta.validation.constraints.NotBlank;

public record ApplyResolutionRequest(
        @NotBlank(message = "Resolution notes cannot be blank")
        String resolutionNotes,
        String comment,
        boolean markResolved
) {}
