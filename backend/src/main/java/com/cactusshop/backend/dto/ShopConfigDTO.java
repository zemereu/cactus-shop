package com.cactusshop.backend.dto;

import java.math.BigDecimal;

// Datele publice de care are nevoie frontend-ul la checkout și în pagina de comenzi.
public record ShopConfigDTO(BigDecimal shippingCost, String iban, String bank, String holder) {}
