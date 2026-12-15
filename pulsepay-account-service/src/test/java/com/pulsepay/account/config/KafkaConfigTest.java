package com.pulsepay.account.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.account.kafka.config.KafkaConfig;

import org.apache.kafka.common.serialization.Serializer;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class KafkaConfigTest {

    private final Serializer<Object> serializer =
        KafkaConfig.stringOrJsonSerializer(new ObjectMapper());

    @Test
    void stringOrJsonSerializer_serializesMapAsJson() {
        byte[] serialized = serializer.serialize("topic", Map.of("accountId", "acc-1"));

        assertEquals("{\"accountId\":\"acc-1\"}", new String(serialized, StandardCharsets.UTF_8));
    }

    @Test
    void stringOrJsonSerializer_preservesStringPayload() {
        byte[] serialized = serializer.serialize("topic", "{\"eventType\":\"ACCOUNT_OPENED\"}");

        assertEquals("{\"eventType\":\"ACCOUNT_OPENED\"}", new String(serialized, StandardCharsets.UTF_8));
    }

    @Test
    void stringOrJsonSerializer_preservesNullTombstones() {
        assertNull(serializer.serialize("topic", null));
    }
}
