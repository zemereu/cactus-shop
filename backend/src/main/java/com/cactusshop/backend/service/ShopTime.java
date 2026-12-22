package com.cactusshop.backend.service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

// Datele se salvează în UTC și se afișează în ora României.
final class ShopTime {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm");

    private ShopTime() {}

    static String format(LocalDateTime utc) {
        return utc.atZone(ZoneOffset.UTC)
                .withZoneSameInstant(ZoneId.of("Europe/Bucharest"))
                .format(FORMAT);
    }
}
