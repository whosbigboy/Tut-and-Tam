package com.whosbigboy.tutandtam.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class AuthDtos {
    private AuthDtos() {
    }

    public record ContractAuthRequest(
            @NotBlank @Size(max = 100) String contractNumber
    ) {
    }

    public record ContractAuthResponse(
            boolean found,
            List<TouristIdentity> members
    ) {
    }

    public record TouristIdentity(
            String touristId,
            String fio
    ) {
    }

    public record LoginRequest(
            @NotBlank @Email @Size(max = 100) String email,
            @NotBlank @Size(max = 100) String password
    ) {
    }

    /** Ответ входа. При ошибке authenticated=false, остальные поля null, HTTP 200 не маскирует отказ. */
    public record LoginResponse(
            boolean authenticated,
            String userId,
            String fio,
            String role,
            String token
    ) {
    }

    public record TouristLoginRequest(
            @NotBlank @Size(max = 100) String contractNumber,
            @NotBlank @Size(max = 36) String touristId
    ) {
    }

    public record SupportRequest(
            @NotBlank @Size(max = 1000) String message
    ) {
    }

    public record FeedbackRequest(
            @NotBlank @Size(max = 36) String tourId,
            @NotNull Integer rating,
            @NotBlank @Size(max = 255) String text
    ) {
    }

    /** Привязка аккаунта соцсети (telegram chat id) к туристу или гиду. */
    public record SocialIdRequest(
            @NotBlank @Size(max = 100) String socialId
    ) {
    }
}
