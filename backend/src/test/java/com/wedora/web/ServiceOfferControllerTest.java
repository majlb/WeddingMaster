package com.wedora.web;

import com.wedora.security.JwtAuthenticationFilter;
import com.wedora.security.JwtService;
import com.wedora.security.SecurityConfig;
import com.wedora.service.ServiceOfferService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ServiceOfferController.class, properties = "app.frontend-url=https://example.test")
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class ServiceOfferControllerTest {
    @Autowired MockMvc mvc;
    @MockBean ServiceOfferService offers;
    @MockBean JwtService jwtService;

    @Test
    void publicListingDoesNotRequireSignIn() throws Exception {
        mvc.perform(get("/api/offers")).andExpect(status().isOk());
        verify(offers).publicOffers();
    }

    @Test
    void anonymousAndCustomerCannotManageOffers() throws Exception {
        mvc.perform(put("/api/suppliers/me/1/services/2/offer")
                .contentType(MediaType.APPLICATION_JSON).content("{\"price\":50,\"active\":true}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void customerCannotManageOffers() throws Exception {
        mvc.perform(get("/api/suppliers/me/1/offers")).andExpect(status().isForbidden());
        mvc.perform(put("/api/suppliers/me/1/services/2/offer")
                .contentType(MediaType.APPLICATION_JSON).content("{\"price\":50,\"active\":true}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "SUPPLIER")
    void invalidOfferIsRejectedBeforeSaving() throws Exception {
        mvc.perform(put("/api/suppliers/me/1/services/2/offer")
                .contentType(MediaType.APPLICATION_JSON).content("{\"price\":-1,\"active\":true}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/suppliers/me/1/services/2/offer")
                .contentType(MediaType.APPLICATION_JSON).content("{\"price\":50}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(offers);
    }
}
