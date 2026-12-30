package com.splitwisepro;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthApiTest extends ApiTest {

    @Test
    void registeredUserCanReadOwnProfile() throws Exception {
        TestUser asha = register("Asha");
        get(asha, "/api/me")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Asha"))
                .andExpect(jsonPath("$.email").value(asha.email()))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void rejectsMissingAndForgedTokens() throws Exception {
        get(null, "/api/me").andExpect(status().isUnauthorized());
        TestUser asha = register("Asha");
        String forged = asha.token().substring(0, asha.token().lastIndexOf('.') + 1) + "AAAA";
        get(new TestUser(asha.id(), "Asha", asha.email(), forged), "/api/me").andExpect(status().isUnauthorized());
    }

    @Test
    void loginIgnoresEmailCaseAndRejectsWrongPassword() throws Exception {
        TestUser asha = register("Asha");
        login(asha.email().toUpperCase(), PASSWORD).andExpect(status().isOk());
        login(asha.email(), "wrong-password").andExpect(status().isUnauthorized());
        login("nobody@example.com", PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void duplicateEmailIsAConflict() throws Exception {
        TestUser asha = register("Asha");
        post(null, "/api/auth/register", """
                {"name": "Copy", "email": "%s", "password": "%s"}""".formatted(asha.email().toUpperCase(), PASSWORD))
                .andExpect(status().isConflict());
    }

    @Test
    void validationErrorsAreReportedPerField() throws Exception {
        post(null, "/api/auth/register", """
                {"name": " ", "email": "not-an-email", "password": "short"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void refreshRotatesTheCookieAndLogoutEndsTheSession() throws Exception {
        TestUser asha = register("Asha");
        Cookie first = refreshCookie(login(asha.email(), PASSWORD));
        assertThat(first.isHttpOnly()).isTrue();
        assertThat(first.getAttribute("SameSite")).isEqualTo("Strict");

        ResultActions refreshed = withCookie("/api/auth/refresh", first).andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
        Cookie second = refreshCookie(refreshed);
        assertThat(second.getValue()).isNotEqualTo(first.getValue());

        withCookie("/api/auth/logout", second).andExpect(status().isNoContent());
        withCookie("/api/auth/refresh", second).andExpect(status().isUnauthorized());
        post(null, "/api/auth/refresh", null).andExpect(status().isUnauthorized());
    }

    @Test
    void repeatedFailuresBlockEvenTheRightPassword() throws Exception {
        TestUser asha = register("Asha");
        for (int i = 0; i < 10; i++) {
            login(asha.email(), "wrong-password").andExpect(status().isUnauthorized());
        }
        login(asha.email(), PASSWORD).andExpect(status().isTooManyRequests());
    }

    private ResultActions login(String email, String password) throws Exception {
        return post(null, "/api/auth/login", """
                {"email": "%s", "password": "%s"}""".formatted(email, password));
    }

    private ResultActions withCookie(String path, Cookie cookie) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path)
                .cookie(new Cookie(cookie.getName(), cookie.getValue())));
    }

    private static Cookie refreshCookie(ResultActions result) {
        return result.andReturn().getResponse().getCookie("refresh_token");
    }
}
