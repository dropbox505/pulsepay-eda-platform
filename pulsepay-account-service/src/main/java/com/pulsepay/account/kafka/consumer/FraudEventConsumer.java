package com.pulsepay.account.kafka.consumer;

import com.pulsepay.account.entity.AccountStatus;
import com.pulsepay.account.events.AccountFraudCheckedEvent;
import com.pulsepay.account.interfaces.AccountRepository;
import com.pulsepay.account.interfaces.CachePort;
import com.pulsepay.account.constants.ApiMessages;
import com.pulsepay.events.config.KafkaTopics;
import com.pulsepay.account.saga.AccountOpeningSaga;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class FraudEventConsumer {

    private final AccountRepository accountRepository;
    private final AccountOpeningSaga accountOpeningSaga;
    private final CachePort cachePort;
    private final ObjectMapper objectMapper;

    @KafkaListener(
        topics = KafkaTopics.ACCOUNT_FRAUD_CHECKED,
        groupId = "${spring.kafka.consumer.group-id}",
        containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void handleFraudCheckedEvent(ConsumerRecord<String, String> record, Acknowledgment acknowledgment) {
        String eventId = record.key();
        log.info("Received fraud checked event. Key: {}, Partition: {}, Offset: {}",
            eventId, record.partition(), record.offset());

        try {
            // Idempotency check
            if (cachePort.isEventProcessed(eventId)) {
                log.info("Fraud event already processed: {}", eventId);
                acknowledgment.acknowledge();
                return;
            }

            AccountFraudCheckedEvent event = objectMapper.readValue(record.value(), AccountFraudCheckedEvent.class);

            processFraudEvent(event);

            // Mark event as processed for idempotency
            cachePort.markEventProcessed(eventId);
            acknowledgment.acknowledge();

            log.info("Fraud event processed successfully for accountId: {}", event.getAccountId());

        } catch (Exception e) {
            log.error("Error processing fraud event for key: {}", eventId, e);
            throw new RuntimeException(ApiMessages.FRAUD_EVENT_PROCESSING_FAILED, e);
        }
    }

    private void processFraudEvent(AccountFraudCheckedEvent event) {
        String accountId = event.getAccountId();

        if (event.isFraudulent()) {
            // Suspend the account immediately on fraud detection
            accountRepository.findByAccountId(accountId).ifPresent(account -> {
                account.setAccountStatus(AccountStatus.SUSPENDED);
                accountRepository.save(account);
                cachePort.evictAccount(accountId);
                log.warn("Account {} suspended due to fraud detection. Score: {}", accountId, event.getFraudScore());
            });
        }

        // Trigger saga state transition based on fraud check result
        accountOpeningSaga.onFraudChecked(
            accountId,
            event.getFraudScore(),
            event.isFraudulent()
        );
    }
}
