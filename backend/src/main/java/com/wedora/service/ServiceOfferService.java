package com.wedora.service;

import com.wedora.domain.ServiceOffer;
import com.wedora.domain.SupplierServiceOffering;
import com.wedora.repository.ServiceOfferRepository;
import com.wedora.repository.SupplierServiceOfferingRepository;
import com.wedora.web.ApiException;
import com.wedora.web.dto.ServiceOfferRequest;
import com.wedora.web.dto.ServiceOfferResponse;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class ServiceOfferService {
    private final ServiceOfferRepository offers;
    private final SupplierServiceOfferingRepository services;
    private final SupplierService suppliers;
    private final Clock clock;

    @Autowired
    public ServiceOfferService(ServiceOfferRepository offers, SupplierServiceOfferingRepository services,
                               SupplierService suppliers) {
        this(offers, services, suppliers, Clock.systemUTC());
    }

    ServiceOfferService(ServiceOfferRepository offers, SupplierServiceOfferingRepository services,
                        SupplierService suppliers, Clock clock) {
        this.offers = offers;
        this.services = services;
        this.suppliers = suppliers;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ServiceOfferResponse> publicOffers() {
        return offers.findPublicCandidates().stream().filter(offer -> offer.isAvailable(clock))
                .map(offer -> ServiceOfferResponse.from(offer, clock)).toList();
    }

    @Transactional(readOnly = true)
    public List<ServiceOfferResponse> ownedOffers(Long supplierId, String email) {
        suppliers.requireOwned(supplierId, email);
        return services.findBySupplierIdOrderByIdAsc(supplierId).stream()
                .map(service -> offers.findByServiceId(service.getId()))
                .flatMap(java.util.Optional::stream)
                .map(offer -> ServiceOfferResponse.from(offer, clock)).toList();
    }

    @Transactional
    public ServiceOfferResponse save(Long supplierId, Long serviceId, String email, ServiceOfferRequest request) {
        var supplier = suppliers.requireOwned(supplierId, email);
        SupplierServiceOffering service = services.findByIdForUpdate(serviceId)
                .filter(item -> item.getSupplier().getId().equals(supplierId))
                .orElseThrow(() -> new ApiException.NotFound("Supplier service not found"));
        if (request.active() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Offer enabled status is required");
        }
        ServiceOffer existing = offers.findByServiceId(serviceId).orElse(null);
        boolean deactivatingUnchangedOffer = !request.active() && existing != null && request.price() != null
                && request.price().compareTo(existing.getOfferPrice()) == 0;
        if (request.price() == null || request.price().signum() < 0 || request.price().scale() > 2
                || (!deactivatingUnchangedOffer
                    && (service.getPrice() == null || request.price().compareTo(service.getPrice()) >= 0))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Offer price must be non-negative and less than the service price");
        }
        String zone = supplier.getTimeZone();
        if ((request.startDate() != null || request.endDate() != null) && (zone == null || zone.isBlank())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Set a supplier time zone before saving a dated offer");
        }
        LocalDate today = LocalDate.now(clock.withZone(zone == null || zone.isBlank() ? ZoneId.of("UTC") : ZoneId.of(zone)));
        if (request.active() && request.endDate() != null && !request.endDate().isAfter(today)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Offer end date must be in the future");
        }
        if (request.startDate() != null && request.endDate() != null
                && request.startDate().isAfter(request.endDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Offer start date must not be after the end date");
        }
        ServiceOffer offer = existing == null ? new ServiceOffer() : existing;
        offer.setService(service);
        offer.setOfferPrice(request.price());
        offer.setStartDate(request.startDate());
        offer.setEndDate(request.endDate());
        offer.setTimeZone(zone == null || zone.isBlank() ? null : zone);
        offer.setActive(request.active());
        return ServiceOfferResponse.from(offers.save(offer), clock);
    }
}
