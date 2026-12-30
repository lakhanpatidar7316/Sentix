package com.lakhan.sentix.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TextAnalysisRequest(
        @Size(max = 120, message = "Title must be under 120 characters")
        String title,

        @NotBlank(message = "Text cannot be empty")
        @Size(max = 20000, message = "Text is too long (max 20,000 characters)")
        String text
) {}