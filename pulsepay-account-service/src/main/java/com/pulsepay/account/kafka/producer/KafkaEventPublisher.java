package com.pulsepay.account.kafka.producer;

import com.pulsepay.account.events.AccountClosedEvent;
import com.pulsepay.account.events.AccountOpenedEvent;
import com.pulsepay.account.events.AccountStatusChangedEvent;
import com.pulsepay.account.events.AccountSuspendedEvent;
import com.pulsepay.account.events.CustomerLoginEvent;
import com.pulsepay.account.events.SagaAccountOpeningCompletedEvent;
import com.pulsepay.account.events.SagaAccountOpeningFailedEvent;
import com.pulsepay.account.interfaces.EventPublisher;
import com.pulsepay.account.kafka.config.KafkaTopics;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

@Component
@RequiredArgsConstructor
@Slf4j
public class KafkaEventPublisher implements EventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;

    private void publishToDlt(String sourceTopic, String key, Object payload, Throwable exception) {
        String dltTopic = sourceTopic + ".DLT";
        log.error("[Kafka] Publishing to DLT topic={} sourceTopic={} key={} error={}",
            dltTopic, sourceTopic, key, exception.getMessage(), exception);

        try {
            kafkaTemplate.send(dltTopic, key, payload)
                .whenComplete((result, dltFailure) -> {
                    if (dltFailure != null) {
                        log.error("[Kafka] Failed to publish to DLT topic={} key={}",
                            dltTopic, key, dltFailure);
                    }
                });
        } catch (Exception dltFailure) {
            log.error("[Kafka] Failed to publish to DLT topic={} key={}",
                dltTopic, key, dltFailure);
        }
    }

    @Override
    public void publishAccountOpenedEvent(AccountOpenedEvent event) {
        log.info("Publishing AccountOpenedEvent for accountId: {}", event.getAccountId());

        CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(
            KafkaTopics.ACCOUNT_OPENED,
            event.getAccountId(),
            event
        );

        future.whenComplete((result, throwable) -> {
            if (throwable != null) {
                log.error("Failed to publish AccountOpenedEvent for accountId: {}. Error: {}",
                    event.getAccountId(), throwable.getMessage(), throwable);
                publishToDlt(KafkaTopics.ACCOUNT_OPENED, event.getAccountId(), event, throwable);
            } else {
                log.debug("AccountOpenedEvent published successfully for accountId: {}. " +
                        "Topic: {}, Partition: {}, Offset: {}",
                    event.getAccountId(),
                    result.getRecordMetadata().topic(),
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset());
            }
        });
    }

    @Override
    public void publishToOutbox(String aggregateId, String eventType, Object payload) {
        // This method is typically not called directly - outbox events are handled by OutboxPublisherService
        // But if needed directly, publish the payload as generic event
        log.debug("publishToOutbox called directly for aggregateId: {}, eventType: {}", aggregateId, eventType);
        publish(deriveTopicFromEventType(eventType), aggregateId, payload);
    }

    @Override
    public void publish(String topic, String key, Object payload) {
        log.debug("Publishing event to topic: {} with key: {}", topic, key);

        try {
            CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(topic, key, payload);

            future.whenComplete((result, throwable) -> {
                if (throwable != null) {
                    log.error("Failed to publish event to topic: {} with key: {}. Error: {}",
                        topic, key, throwable.getMessage(), throwable);
                    publishToDlt(topic, key, payload, throwable);
                } else {
                    log.debug("Event published successfully to topic: {}, partition: {}, offset: {}",
                        topic,
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
                }
            });
        } catch (Exception e) {
            log.error("Error publishing event to topic: {} with key: {}", topic, key, e);
            publishToDlt(topic, key, payload, e);
            throw new RuntimeException("Failed to publish event to Kafka", e);
        }
    }

    public void publishCustomerLoginEvent(CustomerLoginEvent event) {
        log.info("Publishing CustomerLoginEvent for customerId: {}", event.customerId());

        CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(
            KafkaTopics.CUSTOMER_LOGIN,
            event.customerId(),
            event
        );

        future.whenComplete((result, throwable) -> {
            if (throwable != null) {
                log.error("Failed to publish CustomerLoginEvent for customerId: {}. Error: {}",
                    event.customerId(), throwable.getMessage(), throwable);
                publishToDlt(KafkaTopics.CUSTOMER_LOGIN, event.customerId(), event, throwable);
            } else {
                log.debug("CustomerLoginEvent published successfully for customerId: {}. " +
                        "Topic: {}, Partition: {}, Offset: {}",
                    event.customerId(),
                    result.getRecordMetadata().topic(),
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset());
            }
        });
    }

    public void publishAccountStatusChangedEvent(AccountStatusChangedEvent event) {
        log.info("Publishing AccountStatusChangedEvent for accountId: {}", event.accountId());

        CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(
            KafkaTopics.ACCOUNT_STATUS_CHANGED,
            event.accountId(),
            event
        );

        future.whenComplete((result, throwable) -> {
            if (throwable != null) {
                log.error("Failed to publish AccountStatusChangedEvent for accountId: {}. Error: {}",
                    event.accountId(), throwable.getMessage(), throwable);
                publishToDlt(KafkaTopics.ACCOUNT_STATUS_CHANGED, event.accountId(), event, throwable);
            } else {
                log.debug("AccountStatusChangedEvent published successfully for accountId: {}. " +
                        "Topic: {}, Partition: {}, Offset: {}",
                    event.accountId(),
                    result.getRecordMetadata().topic(),
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset());
            }
        });
    }

    public void publishAccountClosedEvent(AccountClosedEvent event) {
        log.info("Publishing AccountClosedEvent for accountId: {}", event.accountId());

        CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(
            KafkaTopics.ACCOUNT_CLOSED,
            event.accountId(),
            event
        );

        future.whenComplete((result, throwable) -> {
            if (throwable != null) {
                log.error("Failed to publish AccountClosedEvent for accountId: {}. Error: {}",
                    event.accountId(), throwable.getMessage(), throwable);
                publishToDlt(KafkaTopics.ACCOUNT_CLOSED, event.accountId(), event, throwable);
            } else {
                log.debug("AccountClosedEvent published successfully for accountId: {}. " +
                        "Topic: {}, Partition: {}, Offset: {}",
                    event.accountId(),
                    result.getRecordMetadata().topic(),
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset());
            }
        });
    }

    public void publishAccountSuspendedEvent(AccountSuspendedEvent event) {
        log.info("Publishing AccountSuspendedEvent for accountId: {}", event.accountId());

        CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(
            KafkaTopics.ACCOUNT_SUSPENDED,
            event.accountId(),
            event
        );

        future.whenComplete((result, throwable) -> {
            if (throwable != null) {
                log.error("Failed to publish AccountSuspendedEvent for accountId: {}. Error: {}",
                    event.accountId(), throwable.getMessage(), throwable);
                publishToDlt(KafkaTopics.ACCOUNT_SUSPENDED, event.accountId(), event, throwable);
            } else {
                log.debug("AccountSuspendedEvent published successfully for accountId: {}. " +
                        "Topic: {}, Partition: {}, Offset: {}",
                    event.accountId(),
                    result.getRecordMetadata().topic(),
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset());
            }
        });
    }

    public void publishSagaCompletedEvent(SagaAccountOpeningCompletedEvent event) {
        log.info("Publishing SagaAccountOpeningCompletedEvent for sagaId: {}", event.sagaId());

        CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(
            KafkaTopics.SAGA_ACCOUNT_OPENING_COMPLETED,
            event.sagaId(),
            event
        );

        future.whenComplete((result, throwable) -> {
            if (throwable != null) {
                log.error("Failed to publish SagaAccountOpeningCompletedEvent for sagaId: {}. Error: {}",
                    event.sagaId(), throwable.getMessage(), throwable);
                publishToDlt(KafkaTopics.SAGA_ACCOUNT_OPENING_COMPLETED, event.sagaId(), event, throwable);
            } else {
                log.debug("SagaAccountOpeningCompletedEvent published successfully for sagaId: {}. " +
                        "Topic: {}, Partition: {}, Offset: {}",
                    event.sagaId(),
                    result.getRecordMetadata().topic(),
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset());
            }
        });
    }

    public void publishSagaFailedEvent(SagaAccountOpeningFailedEvent event) {
        log.info("Publishing SagaAccountOpeningFailedEvent for sagaId: {}", event.sagaId());

        CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(
            KafkaTopics.SAGA_ACCOUNT_OPENING_FAILED,
            event.sagaId(),
            event
        );

        future.whenComplete((result, throwable) -> {
            if (throwable != null) {
                log.error("Failed to publish SagaAccountOpeningFailedEvent for sagaId: {}. Error: {}",
                    event.sagaId(), throwable.getMessage(), throwable);
                publishToDlt(KafkaTopics.SAGA_ACCOUNT_OPENING_FAILED, event.sagaId(), event, throwable);
            } else {
                log.debug("SagaAccountOpeningFailedEvent published successfully for sagaId: {}. " +
                        "Topic: {}, Partition: {}, Offset: {}",
                    event.sagaId(),
                    result.getRecordMetadata().topic(),
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset());
            }
        });
    }

    private String deriveTopicFromEventType(String eventType) {
        return "banking." + eventType.toLowerCase().replace("_", ".");
    }
}
