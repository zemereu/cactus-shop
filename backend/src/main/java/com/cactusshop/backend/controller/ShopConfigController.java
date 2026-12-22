package com.cactusshop.backend.controller;

import com.cactusshop.backend.dto.ShopConfigDTO;
import com.cactusshop.backend.service.ShopSettings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ShopConfigController {

    @Autowired
    private ShopSettings settings;

    @GetMapping("/api/config")
    public ShopConfigDTO config() {
        return new ShopConfigDTO(
                settings.getShippingCost(), settings.getIban(), settings.getBank(), settings.getHolder(),
                settings.getContactEmail(), settings.getContactPhone());
    }
}
