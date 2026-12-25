package com.example.relicv2;

import com.example.relicv2.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.example.relicv2.service.implementations.MailingServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestDatabase.class)
class SignUpAndSignInTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @MockBean MailingServiceImpl mail;

    @ParameterizedTest
    @ValueSource(strings = {"customer", "vendor"})
    void nobodyCanSignUpAsAnAdmin(String form) throws Exception {
        String email = "sneaky-" + form + "@relic.test";

        mvc.perform(signUp(form, email, "admin")).andExpect(status().isBadRequest());

        assertThat(users.existsByEmail(email)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"customer:BUYER", "vendor:SELLER"})
    void buyersAndSellersCanSignUp(String formAndRole) throws Exception {
        String[] parts = formAndRole.split(":");
        String email = "new-" + parts[0] + "@relic.test";

        mvc.perform(signUp(parts[0], email, parts[1])).andExpect(status().isOk());

        assertThat(users.findByUsernameOrEmail(email, email).orElseThrow().getRole().name()).isEqualTo(parts[1]);
    }

    @Test
    void tokenFromSignInCarriesTheRightAccess() throws Exception {
        mvc.perform(signUp("customer", "shopper@relic.test", "BUYER")).andExpect(status().isOk());

        // The admin comes from ADMIN_EMAIL and ADMIN_PASSWORD in application-test.properties.
        String admin = signIn("admin@relic.test", "test-only-admin-password");
        String buyer = signIn("shopper@relic.test", "Example!Pass1");

        mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + admin)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + buyer)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/orders/user").header("Authorization", "Bearer " + buyer)).andExpect(status().isOk());
    }

    private String signIn(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder signUp(
            String form, String email, String role) {
        return post("/api/v1/auth/register/" + form)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"firstname": "Test", "lastname": "User", "username": "%s", "shopname": "Shop %s",
                         "email": "%s", "password": "Example!Pass1", "role": "%s", "phonenumber": "0123456789"}
                        """.formatted(email, email, email, role));
    }
}
