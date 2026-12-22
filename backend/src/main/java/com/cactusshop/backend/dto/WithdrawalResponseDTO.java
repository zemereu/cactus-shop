package com.cactusshop.backend.dto;

// Fără codul comenzii: cine trimite declarația poate cunoaște doar numărul și emailul.
public record WithdrawalResponseDTO(Long id, String purchasedItems, String withdrawalRequestedAt) {}
