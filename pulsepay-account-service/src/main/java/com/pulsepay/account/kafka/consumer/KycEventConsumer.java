package com.pulsepay.account.kafka.consumer;

import com.pulsepay.account.entity.Account;
import com.pulsepay.account.entity.KycStatus;
import com.pulsepay.account.events.AccountKycCompletedEvent;
import com.pulsepay.account.interfaces.AccountRepository;
import com.pulsepay.account.interfaces.CachePort;
import com.pulsepay.account.constants.ApiMessages;
import com.pulsepay.account.constants.KafkaEventConstants;
import com.pulsepay.events.config.KafkaTopics;
import com.pulsepay.account.saga.AccountOpeningSaga;
import com.pulsepay.account.entity.ProcessedEvent;
import com.pulsepay.account.repository.ProcessedEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class KycEventConsumer {

    private final AccountRepository accountRepository;
    private final AccountOpeningSaga accountOpeningSaga;
    private final CachePort cachePort;
    private final ObjectMapper objectMapper;
    private final ProcessedEventRepository processedEventRepository;

    @KafkaListener(
        topics = KafkaTopics.ACCOUNT_KYC_COMPLETED,
        groupId = "${spring.kafka.consumer.group-id}",
        containerFactory = "kafkaListenerContainerFactory"
    )
    @Transactional
    public void handleKycCompletedEvent(ConsumerRecord<String, String> record, Acknowledgment acknowledgment) {
        String eventId = record.key();
        log.info("Received KYC completed event. Key: {}, Partition: {}, Offset: {}",
            eventId, record.partition(), record.offset());

        try {
            // Idempotency check
            if (processedEventRepository.findByConsumerAndEventId(
                    KafkaEventConstants.KYC_CONSUMER, eventId).isPresent()) {
                log.info("KYC event already processed: {}", eventId);
                acknowledgment.acknowledge();
                return;
            }

            AccountKycCompletedEvent event = objectMapper.readValue(record.value(), AccountKycCompletedEvent.class);

            processKycEvent(event);

            processedEventRepository.save(ProcessedEvent.builder()
                    .consumer(KafkaEventConstants.KYC_CONSUMER)
                    .eventId(eventId)
                    .processedAt(LocalDateTime.now())
                    .build());
            acknowledgment.acknowledge();

            log.info("KYC event processed successfully for accountId: {}", event.getAccountId());

        } catch (Exception e) {
            log.error("Error processing KYC event for key: {}", eventId, e);
            throw new RuntimeException(ApiMessages.KYC_EVENT_PROCESSING_FAILED, e);
        }
    }

    private void processKycEvent(AccountKycCompletedEvent event) {
        String accountId = event.getAccountId();

        // Update account KYC status in the database
        accountRepository.findByAccountId(accountId).ifPresent(account -> {
            account.getCustomer().setKycStatus(event.getKycStatus());
            accountRepository.save(account);

            // Evict from cache to force fresh read
            cachePort.evictAccount(accountId);

            log.info("Updated KYC status to {} for account: {}", event.getKycStatus(), accountId);
        });

        // Trigger saga state transition
        accountOpeningSaga.onKycCompleted(
            accountId,
            event.getKycStatus(),
            event.getRejectionReason()
        );
    }
}
