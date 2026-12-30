package com.lakhan.sentix.dto;

public record AuthResponse(
        String token,
        String name,
        String email,
        String role
) {}