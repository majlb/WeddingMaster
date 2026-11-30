package com.wedora.web;

import com.wedora.service.ServiceOfferService;
import com.wedora.web.dto.ServiceOfferRequest;
import com.wedora.web.dto.ServiceOfferResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api")
public class ServiceOfferController {
    private final ServiceOfferService offers;
    public ServiceOfferController(ServiceOfferService offers) { this.offers = offers; }

    @GetMapping("/offers")
    public List<ServiceOfferResponse> list() { return offers.publicOffers(); }

    @GetMapping("/suppliers/me/{supplierId}/offers")
    public List<ServiceOfferResponse> owned(@PathVariable Long supplierId, @AuthenticationPrincipal String email) {
        return offers.ownedOffers(supplierId, email);
    }

    @PutMapping("/suppliers/me/{supplierId}/services/{serviceId}/offer")
    public ServiceOfferResponse save(@PathVariable Long supplierId, @PathVariable Long serviceId,
                                     @AuthenticationPrincipal String email,
                                     @Valid @RequestBody ServiceOfferRequest request) {
        return offers.save(supplierId, serviceId, email, request);
    }
}
