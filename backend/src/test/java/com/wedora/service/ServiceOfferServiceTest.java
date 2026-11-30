package com.wedora.service;

import com.wedora.domain.*;
import com.wedora.repository.ServiceOfferRepository;
import com.wedora.repository.SupplierServiceOfferingRepository;
import com.wedora.web.ApiException;
import com.wedora.web.dto.ServiceOfferRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ServiceOfferServiceTest {
    @Mock ServiceOfferRepository offers;
    @Mock SupplierServiceOfferingRepository services;
    @Mock SupplierService suppliers;
    ServiceOfferService subject;
    Supplier supplier;
    SupplierServiceOffering service;
    Clock clock = Clock.fixed(Instant.parse("2026-03-28T23:30:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void setup() {
        subject = new ServiceOfferService(offers, services, suppliers, clock);
        supplier = new Supplier();
        supplier.setId(1L);
        supplier.setBusinessName("Flowers");
        supplier.setTimeZone("Europe/Paris");
        service = new SupplierServiceOffering();
        service.setId(2L);
        service.setSupplier(supplier);
        service.setName("Bouquet");
        service.setPrice(new BigDecimal("100.00"));
    }

    private void owned() {
        when(suppliers.requireOwned(1L, "owner")).thenReturn(supplier);
        when(services.findByIdForUpdate(2L)).thenReturn(Optional.of(service));
    }

    @Test
    void validatesPriceDatesAndTimeZone() {
        owned();
        assertThatThrownBy(() -> subject.save(1L, 2L, "owner",
                new ServiceOfferRequest(new BigDecimal("100"), null, null, true))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> subject.save(1L, 2L, "owner",
                new ServiceOfferRequest(new BigDecimal("50"), null, LocalDate.of(2026, 3, 29), true)))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> subject.save(1L, 2L, "owner",
                new ServiceOfferRequest(new BigDecimal("50"), LocalDate.of(2026, 4, 2), LocalDate.of(2026, 4, 1), true)))
                .isInstanceOf(ApiException.class);
        supplier.setTimeZone(null);
        assertThatThrownBy(() -> subject.save(1L, 2L, "owner",
                new ServiceOfferRequest(new BigDecimal("50"), LocalDate.of(2026, 4, 1), null, true)))
                .isInstanceOf(ApiException.class);
        verify(offers, never()).save(any());
    }

    @Test
    void createsAndReusesOneOfferAndAllowsInactiveWithoutDates() {
        owned();
        when(offers.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        ServiceOffer existing = new ServiceOffer();
        existing.setId(4L);
        when(offers.findByServiceId(2L)).thenReturn(Optional.of(existing));
        var saved = subject.save(1L, 2L, "owner",
                new ServiceOfferRequest(new BigDecimal("50"), null, null, true));
        assertThat(saved.id()).isEqualTo(4L);
        assertThat(saved.status()).isEqualTo("ACTIVE");
        var disabled = subject.save(1L, 2L, "owner",
                new ServiceOfferRequest(new BigDecimal("50"), null, null, false));
        assertThat(disabled.status()).isEqualTo("INACTIVE");
        verify(offers, times(2)).save(existing);
    }

    @Test
    void supplierMustOwnTheService() {
        when(suppliers.requireOwned(1L, "owner")).thenReturn(supplier);
        Supplier other = new Supplier();
        other.setId(99L);
        service.setSupplier(other);
        when(services.findByIdForUpdate(2L)).thenReturn(Optional.of(service));
        assertThatThrownBy(() -> subject.save(1L, 2L, "owner",
                new ServiceOfferRequest(new BigDecimal("50"), null, null, true)))
                .isInstanceOf(ApiException.NotFound.class);
        verify(offers, never()).save(any());
    }

    @Test
    void datesUseSupplierZoneAndIncludeFinalDayAcrossDst() {
        ServiceOffer offer = new ServiceOffer();
        offer.setService(service);
        offer.setOfferPrice(new BigDecimal("50"));
        offer.setActive(true);
        offer.setTimeZone("Europe/Paris");
        offer.setStartDate(LocalDate.of(2026, 3, 29));
        offer.setEndDate(LocalDate.of(2026, 3, 29));
        assertThat(offer.status(Clock.fixed(Instant.parse("2026-03-28T22:59:59Z"), ZoneOffset.UTC))).isEqualTo("SCHEDULED");
        assertThat(offer.status(clock)).isEqualTo("ACTIVE");
        assertThat(offer.status(Clock.fixed(Instant.parse("2026-03-29T21:59:59Z"), ZoneOffset.UTC))).isEqualTo("ACTIVE");
        assertThat(offer.status(Clock.fixed(Instant.parse("2026-03-29T22:00:00Z"), ZoneOffset.UTC))).isEqualTo("EXPIRED");
        assertThat(com.wedora.web.dto.ServiceOfferResponse.from(offer, clock).expiresAt())
                .isEqualTo(Instant.parse("2026-03-29T22:00:00Z"));
    }

    @Test
    void publicListHidesExpiredScheduledAndInvalidPrices() {
        ServiceOffer offer = new ServiceOffer();
        offer.setService(service);
        offer.setOfferPrice(new BigDecimal("50"));
        offer.setActive(true);
        offer.setTimeZone("Europe/Paris");
        when(offers.findPublicCandidates()).thenReturn(List.of(offer));
        assertThat(subject.publicOffers()).hasSize(1);
        offer.setStartDate(LocalDate.of(2026, 3, 30));
        assertThat(subject.publicOffers()).isEmpty();
        offer.setStartDate(null);
        offer.setEndDate(LocalDate.of(2026, 3, 28));
        assertThat(subject.publicOffers()).isEmpty();
        offer.setEndDate(null);
        service.setPrice(new BigDecimal("40"));
        assertThat(subject.publicOffers()).isEmpty();
    }
}
