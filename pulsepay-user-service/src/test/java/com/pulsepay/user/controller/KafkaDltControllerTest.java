package com.pulsepay.user.controller;

import com.pulsepay.user.entity.KafkaDltMessage;
import com.pulsepay.user.enums.DltMessageStatus;
import com.pulsepay.user.service.KafkaDltService;
import com.pulsepay.user.filter.JwtAuthenticationFilter;
import com.pulsepay.user.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(KafkaDltController.class)
class KafkaDltControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private KafkaDltService kafkaDltService;

    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    @Test
    void listRequiresAdminAndReturnsPage() throws Exception {
        KafkaDltMessage message = kafkaDltMessage();
        Page<KafkaDltMessage> page = new PageImpl<>(List.of(message));
        when(kafkaDltService.findAll(any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/api/v1/user/dlt")
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].eventId").value("EVT-DLT-1"));
    }

    @Test
    void getReturnsDltMessageForAdmin() throws Exception {
        UUID id = UUID.randomUUID();
        when(kafkaDltService.findById(id)).thenReturn(kafkaDltMessage());

        mockMvc.perform(get("/api/v1/user/dlt/" + id)
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.eventId").value("EVT-DLT-1"));
    }

    @Test
    void retryAndResolveInvokeService() throws Exception {
        UUID id = UUID.randomUUID();
        KafkaDltMessage message = kafkaDltMessage();
        when(kafkaDltService.retryNow(id)).thenReturn(message);
        when(kafkaDltService.findById(id)).thenReturn(message);

        mockMvc.perform(post("/api/v1/user/dlt/" + id + "/retry")
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(post("/api/v1/user/dlt/" + id + "/resolve")
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(kafkaDltService).retryNow(eq(id));
        verify(kafkaDltService).resolve(eq(id));
    }

    private KafkaDltMessage kafkaDltMessage() {
        return KafkaDltMessage.builder()
                .id(UUID.randomUUID())
                .eventId("EVT-DLT-1")
                .originalTopic("pulsepay.user.registered")
                .dltTopic("pulsepay.user.registered.DLT")
                .messageKey("USER-1")
                .payload("{\"eventId\":\"EVT-DLT-1\"}")
                .headers("{\"pulsepay.event.id\":\"EVT-DLT-1\"}")
                .errorMessage("Kafka unavailable")
                .retryCount(1)
                .maxRetries(5)
                .status(DltMessageStatus.PENDING)
                .createdAt(Instant.now())
                .nextRetryAt(Instant.now().plusSeconds(30))
                .build();
    }
}
