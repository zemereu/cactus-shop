package com.cactusshop.backend.dto;

import java.math.BigDecimal;

// Datele publice de care are nevoie frontend-ul: livrare, plată și contact.
public record ShopConfigDTO(BigDecimal shippingCost, String iban, String bank, String holder,
        String contactEmail, String contactPhone) {}
