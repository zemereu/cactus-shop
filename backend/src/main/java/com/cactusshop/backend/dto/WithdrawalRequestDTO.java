package com.cactusshop.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Declarația online de retragere din contract (OUG 34/2014, modificată prin OUG 18/2026).
public record WithdrawalRequestDTO(
        @NotBlank(message = "Numele este obligatoriu.")
        @Size(max = 255) String name,
        @NotBlank(message = "Numărul sau codul comenzii este obligatoriu.")
        @Size(max = 64) String orderReference, // "12", "#12" sau codul din emailul de confirmare
        @NotBlank(message = "Adresa de email este obligatorie.")
        @Email(message = "Adresa de email nu este validă.")
        @Size(max = 255) String email,
        @Size(max = 1000, message = "Detaliile pot avea cel mult 1000 de caractere.") String details
) {}
