package com.pulsepay.discovery;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = SecurityConfigTest.TestController.class)
@Import({SecurityConfig.class, SecurityConfigTest.TestController.class})
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void privateRoutesRequireAuthentication() throws Exception {
        mockMvc.perform(get("/private"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void authenticatedUsersCanAccessPrivateRoutes() throws Exception {
        mockMvc.perform(get("/private").with(user("tester")))
            .andExpect(status().isOk());
    }

    @Test
    void eurekaRoutesDoNotRequireCsrfTokens() throws Exception {
        mockMvc.perform(post("/eureka/register").with(user("tester")))
            .andExpect(status().isOk());
    }

    @RestController
    public static class TestController {

        @GetMapping("/private")
        String privateRoute() {
            return "ok";
        }

        @PostMapping("/eureka/register")
        String register() {
            return "ok";
        }
    }
}
