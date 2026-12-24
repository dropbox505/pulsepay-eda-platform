package com.pulsepay.notification.kafka.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KafkaConsumerConfigTest {

    @Test
    void objectMapperBeanSupportsJavaTimeAndUsesIsoStrings() throws Exception {
        ObjectMapper objectMapper = new KafkaConsumerConfig().objectMapper();

        assertEquals("\"2024-01-02T03:04:05Z\"",
                objectMapper.writeValueAsString(Instant.parse("2024-01-02T03:04:05Z")));
    }
}
