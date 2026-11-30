package com.wedora.repository;

import com.wedora.domain.ServiceOffer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ServiceOfferRepository extends JpaRepository<ServiceOffer, Long> {
    Optional<ServiceOffer> findByServiceId(Long serviceId);

    @Query("select o from ServiceOffer o join fetch o.service s join fetch s.supplier supplier "
            + "join fetch s.category where o.active = true and supplier.approved = true and supplier.active = true")
    List<ServiceOffer> findPublicCandidates();
}
