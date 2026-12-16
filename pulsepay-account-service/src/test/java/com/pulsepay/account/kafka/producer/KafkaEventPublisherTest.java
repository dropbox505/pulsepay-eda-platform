package com.pulsepay.account.kafka.producer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.account.kafka.producer.KafkaEventPublisher;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("KafkaEventPublisher DLT Tests")
class KafkaEventPublisherTest {

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Mock
    private ObjectMapper objectMapper;

    private KafkaEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new KafkaEventPublisher(kafkaTemplate, objectMapper);
    }

    @Test
    @DisplayName("publish routes a failed source-topic send to the corresponding DLT")
    void publish_failure_routesToDlt() {
        CompletableFuture<SendResult<String, Object>> failed =
            new CompletableFuture<>();
        failed.completeExceptionally(new RuntimeException("broker unavailable"));

        when(kafkaTemplate.send(eq("pulsepay.account.status.changed"),
            eq("ACC-001"), eq("{\"status\":\"PENDING_KYC\"}")))
            .thenReturn(failed);
        when(kafkaTemplate.send(eq("pulsepay.account.status.changed.DLT"),
            eq("ACC-001"), eq("{\"status\":\"PENDING_KYC\"}")))
            .thenReturn(new CompletableFuture<>());

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
            publisher.publish("pulsepay.account.status.changed", "ACC-001",
                "{\"status\":\"PENDING_KYC\"}")
        ).isInstanceOf(RuntimeException.class);

        verify(kafkaTemplate).send("pulsepay.account.status.changed",
            "ACC-001", "{\"status\":\"PENDING_KYC\"}");
        verify(kafkaTemplate).send("pulsepay.account.status.changed.DLT",
            "ACC-001", "{\"status\":\"PENDING_KYC\"}");
    }
}
