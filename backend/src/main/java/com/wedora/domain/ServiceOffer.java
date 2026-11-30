package com.wedora.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

@Entity
@Table(name = "service_offers")
@Getter
@Setter
@NoArgsConstructor
public class ServiceOffer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id", nullable = false, unique = true)
    private SupplierServiceOffering service;

    @Column(name = "offer_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal offerPrice;
    private LocalDate startDate;
    private LocalDate endDate;
    @Column(length = 100)
    private String timeZone;
    @Column(nullable = false)
    private boolean active;

    public String status(Clock clock) {
        if (!active) return "INACTIVE";
        LocalDate today = LocalDate.now(clock.withZone(timeZone == null ? ZoneId.of("UTC") : ZoneId.of(timeZone)));
        if (endDate != null && today.isAfter(endDate)) return "EXPIRED";
        if (startDate != null && today.isBefore(startDate)) return "SCHEDULED";
        return "ACTIVE";
    }

    public boolean isAvailable(Clock clock) {
        return "ACTIVE".equals(status(clock)) && service.getPrice() != null
                && offerPrice.compareTo(service.getPrice()) < 0;
    }
}
