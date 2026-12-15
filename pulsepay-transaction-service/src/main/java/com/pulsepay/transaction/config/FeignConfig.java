package com.pulsepay.transaction.config;

import com.pulsepay.transaction.exception.ServiceUnavailableException;
import feign.Response;
import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Feign client configuration that registers a custom error decoder for translating HTTP error responses to domain exceptions.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
public class FeignConfig {

    /** Registers the custom TransactionFeignErrorDecoder as the Feign error decoder bean. */
    @Bean
    public ErrorDecoder errorDecoder() {
        return new TransactionFeignErrorDecoder();
    }

    /**
     * Custom Feign error decoder that maps 5xx gateway errors to ServiceUnavailableException.
     *
     * @author hamaridi
     * @date 11-12-2026
     */
    static class TransactionFeignErrorDecoder implements ErrorDecoder {

        private final ErrorDecoder defaultDecoder = new Default();

        /** Decodes Feign HTTP error responses, converting 502/503/504 into ServiceUnavailableException. */
        @Override
        public Exception decode(String methodKey, Response response) {
            if (response.status() == 503 || response.status() == 502 || response.status() == 504) {
                return new ServiceUnavailableException(
                        "Account service unavailable (HTTP " + response.status() + "): " + methodKey);
            }
            return defaultDecoder.decode(methodKey, response);
        }
    }
}
