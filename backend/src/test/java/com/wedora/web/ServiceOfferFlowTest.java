package com.wedora.web;

import com.wedora.domain.*;
import com.wedora.service.EmailNotificationService;
import com.wedora.service.UserNotificationService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:offer-flow;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.ai.provider=ollama"
})
@AutoConfigureMockMvc
@Transactional
class ServiceOfferFlowTest {
    @Autowired MockMvc mvc;
    @Autowired EntityManager entityManager;
    @MockBean EmailNotificationService emailNotifications;
    @MockBean UserNotificationService userNotifications;

    @Test
    void supplierPublishesAndCustomerRequestsTheDiscountedPrice() throws Exception {
        AppUser owner = user("offer-owner", Role.SUPPLIER);
        AppUser couple = user("offer-couple", Role.CUSTOMER);
        entityManager.persist(owner);
        entityManager.persist(couple);
        Category category = new Category();
        category.setName("Special offer category");
        category.setSlug("offer-category");
        entityManager.persist(category);
        Supplier supplier = new Supplier();
        supplier.setOwner(owner);
        supplier.setBusinessName("Offer supplier");
        supplier.setSlug("offer-supplier");
        supplier.setLocation("Paris");
        supplier.setTimeZone("Europe/Paris");
        supplier.setCategory(category);
        supplier.setApproved(true);
        entityManager.persist(supplier);
        SupplierServiceOffering service = new SupplierServiceOffering();
        service.setSupplier(supplier);
        service.setCategory(category);
        service.setName("Flowers");
        service.setPrice(new BigDecimal("100.00"));
        service.setPricingType(PricingType.PERSON);
        service.setMaximumAmount(10);
        entityManager.persist(service);
        entityManager.flush();
        String base = "/api/suppliers/me/" + supplier.getId() + "/services/" + service.getId() + "/offer";

        mvc.perform(put(base).with(authentication(auth(owner, "SUPPLIER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":75,\"startDate\":null,\"endDate\":null,\"active\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));
        mvc.perform(get("/api/offers")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].serviceId").value(service.getId()))
                .andExpect(jsonPath("$[0].regularPrice").value(100))
                .andExpect(jsonPath("$[0].price").value(75));

        String request = """
                {"supplierId":%d,"serviceOfferingId":%d,"eventDate":"%s","quantity":2,"expectedServicePrice":75}
                """.formatted(supplier.getId(), service.getId(), LocalDate.now().plusDays(10));
        mvc.perform(post("/api/bookings").with(authentication(auth(couple, "CUSTOMER")))
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isOk()).andExpect(jsonPath("$.servicePrice").value(75))
                .andExpect(jsonPath("$.quantity").value(2));

        mvc.perform(put(base).with(authentication(auth(owner, "SUPPLIER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":75,\"active\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INACTIVE"));
        mvc.perform(get("/api/offers")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(post("/api/bookings").with(authentication(auth(couple, "CUSTOMER")))
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isConflict());
    }

    private AppUser user(String name, Role role) {
        AppUser user = new AppUser();
        user.setName(name);
        user.setUsername(name);
        user.setEmail(name + "@example.test");
        user.setPasswordHash("hash");
        user.setRole(role);
        return user;
    }

    private UsernamePasswordAuthenticationToken auth(AppUser user, String role) {
        return new UsernamePasswordAuthenticationToken(user.getEmail(), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }
}
