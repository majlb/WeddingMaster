package com.wedora.web.dto;

import com.wedora.domain.ServiceOffer;
import com.wedora.domain.TranslationSupport;
import com.wedora.domain.PricingType;
import org.springframework.context.i18n.LocaleContextHolder;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

public record ServiceOfferResponse(
        Long id, Long serviceId, Long supplierId, String supplierSlug, String supplierName,
        String location, List<String> countryCodes, String serviceName, String description, String imageUrl,
        BigDecimal regularPrice, BigDecimal price, String currency, PricingType pricingType,
        LocalDate startDate, LocalDate endDate, String timeZone, Instant expiresAt, String status
) {
    public static ServiceOfferResponse from(ServiceOffer offer, Clock clock) {
        var service = offer.getService();
        var supplier = service.getSupplier();
        var language = LocaleContextHolder.getLocale().getLanguage();
        return new ServiceOfferResponse(offer.getId(), service.getId(), supplier.getId(), supplier.getSlug(),
                TranslationSupport.value(supplier.getLocalizedContent(), language, "businessName", supplier.getBusinessName()),
                TranslationSupport.value(supplier.getLocalizedContent(), language, "location", supplier.getLocation()),
                supplier.getCountryCodes(),
                TranslationSupport.value(service.getLocalizedContent(), language, "name", service.getName()),
                TranslationSupport.value(service.getLocalizedContent(), language, "description", service.getDescription()),
                service.getImageUrl() != null ? service.getImageUrl() : supplier.getMainImageUrl(),
                service.getPrice(), offer.getOfferPrice(), supplier.getCurrency(), service.getPricingType(),
                offer.getStartDate(), offer.getEndDate(), offer.getTimeZone(),
                offer.getEndDate() == null ? null : offer.getEndDate().plusDays(1)
                        .atStartOfDay(ZoneId.of(offer.getTimeZone())).toInstant(),
                offer.status(clock));
    }
}
