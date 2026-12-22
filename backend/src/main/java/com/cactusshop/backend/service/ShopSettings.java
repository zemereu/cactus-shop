package com.cactusshop.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

// Setările magazinului, citite din variabilele de mediu (vezi application.properties).
@Component
public class ShopSettings {

    private final BigDecimal shippingCost;
    private final String iban;
    private final String bank;
    private final String holder;
    private final int unpaidOrderDays;
    private final String orderNotifyEmail;
    private final String contactEmail;
    private final String contactPhone;

    public ShopSettings(
            @Value("${shop.shipping-cost}") BigDecimal shippingCost,
            @Value("${shop.bank.iban}") String iban,
            @Value("${shop.bank.name}") String bank,
            @Value("${shop.bank.holder}") String holder,
            @Value("${shop.unpaid-order-days}") int unpaidOrderDays,
            @Value("${shop.order-notify-email}") String orderNotifyEmail,
            @Value("${shop.contact-email}") String contactEmail,
            @Value("${shop.contact-phone}") String contactPhone) {

        if (shippingCost.signum() < 0) {
            throw new IllegalArgumentException("SHIPPING_COST nu poate fi negativ.");
        }

        this.shippingCost = shippingCost.setScale(2, RoundingMode.HALF_UP);
        this.iban = iban.trim();
        this.bank = bank.trim();
        this.holder = holder.trim();
        this.unpaidOrderDays = unpaidOrderDays;
        this.orderNotifyEmail = orderNotifyEmail.trim();
        this.contactEmail = contactEmail.trim();
        this.contactPhone = contactPhone.trim();
    }

    public BigDecimal getShippingCost() { return shippingCost; }
    public String getIban() { return iban; }
    public String getBank() { return bank; }
    public String getHolder() { return holder; }
    public int getUnpaidOrderDays() { return unpaidOrderDays; }
    public String getOrderNotifyEmail() { return orderNotifyEmail; }
    public String getContactEmail() { return contactEmail; }
    public String getContactPhone() { return contactPhone; }
}
