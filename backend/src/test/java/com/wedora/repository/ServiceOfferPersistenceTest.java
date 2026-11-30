package com.wedora.repository;

import com.wedora.domain.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.math.BigDecimal;
import java.sql.DriverManager;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:service-offer;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ServiceOfferPersistenceTest {
    @Autowired EntityManager entityManager;
    @Autowired ServiceOfferRepository offers;

    @Test
    void publicQueryFiltersSuppliersAndLoadsAssociatedService() {
        AppUser owner = new AppUser();
        owner.setName("Supplier");
        owner.setUsername("supplier");
        owner.setEmail("supplier@example.test");
        owner.setPasswordHash("hash");
        owner.setRole(Role.SUPPLIER);
        entityManager.persist(owner);
        Category category = new Category();
        category.setName("Flowers");
        category.setSlug("flowers");
        entityManager.persist(category);
        Supplier supplier = new Supplier();
        supplier.setOwner(owner);
        supplier.setBusinessName("Flowers");
        supplier.setSlug("flowers");
        supplier.setLocation("Paris");
        supplier.setApproved(true);
        supplier.setActive(true);
        entityManager.persist(supplier);
        SupplierServiceOffering service = new SupplierServiceOffering();
        service.setSupplier(supplier);
        service.setCategory(category);
        service.setName("Bouquet");
        service.setPrice(new BigDecimal("100"));
        entityManager.persist(service);
        ServiceOffer offer = new ServiceOffer();
        offer.setService(service);
        offer.setOfferPrice(new BigDecimal("75"));
        offer.setActive(true);
        entityManager.persist(offer);
        entityManager.flush();
        entityManager.clear();

        assertThat(offers.findPublicCandidates()).singleElement()
                .satisfies(item -> assertThat(item.getService().getSupplier().getBusinessName()).isEqualTo("Flowers"));
        supplier = entityManager.find(Supplier.class, supplier.getId());
        supplier.setApproved(false);
        entityManager.flush();
        assertThat(offers.findPublicCandidates()).isEmpty();
    }

    @Test
    void migrationEnforcesOneOfferPerServiceAndCascadesDeletion() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:h2:mem:offer-migration;MODE=PostgreSQL")) {
            connection.createStatement().execute("CREATE TABLE supplier_services (id BIGINT PRIMARY KEY)");
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/migration/V24__service_offers.sql"));
            connection.createStatement().execute("INSERT INTO supplier_services(id) VALUES (1)");
            connection.createStatement().execute("INSERT INTO service_offers(service_id, offer_price) VALUES (1, 50)");
            assertThatThrownBy(() -> connection.createStatement().execute(
                    "INSERT INTO service_offers(service_id, offer_price) VALUES (1, 40)"))
                    .isInstanceOf(java.sql.SQLException.class);
            connection.createStatement().execute("DELETE FROM supplier_services WHERE id = 1");
            try (var rows = connection.createStatement().executeQuery("SELECT COUNT(*) FROM service_offers")) {
                rows.next();
                assertThat(rows.getInt(1)).isZero();
            }
        }
    }
}
