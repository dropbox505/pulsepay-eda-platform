package com.pulsepay.account.interfaces;

import com.pulsepay.account.events.AccountOpenedEvent;

public interface EventPublisher {

    /**
     * Publishes an account opened event to the messaging system.
     *
     * @param event the account opened event
     */
    void publishAccountOpenedEvent(AccountOpenedEvent event);

    /**
     * Publishes an arbitrary event to the outbox for guaranteed delivery.
     *
     * @param aggregateId   the ID of the aggregate
     * @param eventType     the type of event
     * @param payload       the event payload
     */
    void publishToOutbox(String aggregateId, String eventType, Object payload);

    /**
     * Publishes any event to a specified topic.
     *
     * @param topic   the Kafka topic
     * @param key     the message key
     * @param payload the event payload
     */
    void publish(String topic, String key, Object payload);
}
