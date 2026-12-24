package com.pulsepay.user.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pulsepay.events.config.KafkaTopics;
import com.pulsepay.user.event.UserDomainEvent;
import com.pulsepay.user.repository.KafkaDltMessageRepository;
import com.pulsepay.user.constants.DltRetryConstants;
import com.pulsepay.user.constants.KafkaDltRetryProperties;
import com.pulsepay.user.entity.KafkaDltMessage;
import com.pulsepay.user.enums.DltMessageStatus;

import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Slf4j
@Service
public class KafkaDltService {

    private static final String HEADER_EVENT_ID = "pulsepay.event.id";
    private static final String HEADER_EVENT_TYPE = "pulsepay.event.type";
    private static final String HEADER_CORRELATION_ID = "pulsepay.correlation.id";
    private static final String HEADER_ORIGINAL_TOPIC = "kafka.original.topic";
    private static final String HEADER_ORIGINAL_KEY = "kafka.original.key";

    private final KafkaTemplate<Object, Object> kafkaTemplate;
    private final KafkaDltMessageRepository repository;
    private final ObjectMapper objectMapper;
    private final KafkaDltRetryProperties properties;

    public KafkaDltService(KafkaTemplate<Object, Object> kafkaTemplate, KafkaDltMessageRepository repository,
	    ObjectMapper objectMapper, KafkaDltRetryProperties properties) {
	this.kafkaTemplate = kafkaTemplate;
	this.repository = repository;
	this.objectMapper = objectMapper;
	this.properties = properties;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public KafkaDltMessage captureAndPublish(String originalTopic, String messageKey, UserDomainEvent event,
	    Throwable error) {
	String dltTopic = KafkaTopics.dlt(originalTopic);
	String eventId = event.eventId();

	if (eventId == null || eventId.isBlank()) {
	    eventId = UUID.randomUUID().toString();
	}

	var existing = repository.findByEventIdAndDltTopic(eventId, dltTopic);
	if (existing.isPresent()) {
	    log.warn("Kafka DLT message already exists eventId={} dltTopic={} id={}", eventId, dltTopic,
		    existing.get().getId());
	    return existing.get();
	}

	String payload;
	try {
	    payload = objectMapper.writeValueAsString(event);
	} catch (JsonProcessingException ex) {
	    log.error("Could not serialize user DLT payload eventId={} topic={} ", eventId, originalTopic, ex);
	    payload = "{}";
	    error = new IllegalArgumentException("Payload serialization failed: " + ex.getOriginalMessage(), ex);
	}

	Map<String, String> headers = new LinkedHashMap<>();
	headers.put(HEADER_EVENT_ID, eventId);
	headers.put(HEADER_EVENT_TYPE, event.eventType());
	headers.put(HEADER_CORRELATION_ID, event.correlationId());
	headers.put(HEADER_ORIGINAL_TOPIC, originalTopic);
	headers.put(HEADER_ORIGINAL_KEY, messageKey);

	KafkaDltMessage dltMessage = KafkaDltMessage.builder().id(UUID.randomUUID()).eventId(eventId)
		.originalTopic(originalTopic).dltTopic(dltTopic).messageKey(messageKey).payload(payload)
		.headers(toJson(headers)).errorMessage(safeErrorMessage(error)).retryCount(0)
		.maxRetries(properties.getMaxRetries()).status(DltMessageStatus.PENDING)
		.nextRetryAt(Instant.now().plusMillis(properties.getInitialDelayMs())).originalPartition(null).originalOffset(null).build();

	KafkaDltMessage saved = repository.save(dltMessage);

	try {
	    JsonNode payloadNode = objectMapper.readTree(payload);
	    send(dltTopic, messageKey, payloadNode, headers);
	    log.warn("User Kafka message captured in DLT eventId={} originalTopic={} dltTopic={}", eventId,
		    originalTopic, dltTopic);
	} catch (Exception publishError) {
	    saved.setErrorMessage(saved.getErrorMessage() + "; DLT publish failed: " + safeErrorMessage(publishError));
	    saved.setNextRetryAt(Instant.now().plusMillis(properties.getInitialDelayMs()));
	    repository.save(saved);
	    log.error("Failed to publish captured user event to DLT eventId={} dltTopic={}", eventId, dltTopic,
		    publishError);
	}

	return saved;
    }

    @Scheduled(fixedDelayString = "${" + DltRetryConstants.FIXED_DELAY_PROPERTY + ":"
	    + DltRetryConstants.DEFAULT_FIXED_DELAY_MS + "}")
    @Transactional
    public void retryEligibleMessages() {
	if (!properties.isEnabled()) {
	    return;
	}

	List<KafkaDltMessage> messages = repository.findEligibleForRetry(Instant.now(), properties.getBatchSize());

	for (KafkaDltMessage message : messages) {
	    retryMessage(message);
	}
    }

    private void retryMessage(KafkaDltMessage message) {
	message.setStatus(DltMessageStatus.RETRYING);
	repository.saveAndFlush(message);

	int nextRetryCount = message.getRetryCount() + 1;
	Instant now = Instant.now();
	message.setRetryCount(nextRetryCount);
	message.setLastRetryAt(now);

	try {
	    JsonNode payload = objectMapper.readTree(message.getPayload());
	    Map<String, String> headers = readHeaders(message.getHeaders());
	    send(message.getOriginalTopic(), message.getMessageKey(), payload, headers);
	    message.setStatus(DltMessageStatus.REPUBLISHED);
	    message.setResolvedAt(null);
	    message.setNextRetryAt(null);
	    repository.save(message);
	    log.info("User DLT message republished eventId={} originalTopic={} retryCount={}", message.getEventId(),
		    message.getOriginalTopic(), nextRetryCount);
	} catch (Exception ex) {
	    if (nextRetryCount >= message.getMaxRetries()) {
		message.setStatus(DltMessageStatus.EXHAUSTED);
		message.setNextRetryAt(null);
		log.error("User DLT retry exhausted eventId={} originalTopic={} retryCount={}", message.getEventId(),
			message.getOriginalTopic(), nextRetryCount, ex);
	    } else {
		message.setStatus(DltMessageStatus.PENDING);
		message.setNextRetryAt(now.plusMillis(calculateBackoff(nextRetryCount)));
		log.warn("User DLT retry failed eventId={} originalTopic={} retryCount={} nextRetryAt={}",
			message.getEventId(), message.getOriginalTopic(), nextRetryCount, message.getNextRetryAt(), ex);
	    }
	    message.setErrorMessage(safeErrorMessage(ex));
	    repository.save(message);
	}
    }

    @Transactional
    public void resolve(UUID id) {
	KafkaDltMessage message = repository.findById(id)
		.orElseThrow(() -> new IllegalArgumentException("Kafka DLT message not found"));
	message.setStatus(DltMessageStatus.RESOLVED);
	message.setResolvedAt(Instant.now());
	message.setNextRetryAt(null);
	repository.save(message);
    }

    @Transactional(readOnly = true)
    public Page<KafkaDltMessage> findAll(Pageable pageable) {
	return repository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public KafkaDltMessage findById(UUID id) {
	return repository.findById(id).orElseThrow(() -> new IllegalArgumentException("Kafka DLT message not found"));
    }

    @Transactional
    public KafkaDltMessage retryNow(UUID id) {
	KafkaDltMessage message = repository.findById(id)
		.orElseThrow(() -> new IllegalArgumentException("Kafka DLT message not found"));
	if (message.getStatus() == DltMessageStatus.RESOLVED || message.getStatus() == DltMessageStatus.REPUBLISHED) {
	    throw new IllegalStateException("Republished or resolved Kafka DLT message cannot be retried");
	}
	retryMessage(message);
	return repository.findById(id).orElse(message);
    }

    private void send(String topic, String key, Object payload, Map<String, String> headers)
	    throws InterruptedException, ExecutionException, TimeoutException {
	ProducerRecord<Object, Object> record = new ProducerRecord<>(topic, null, key, payload);
	headers.forEach((name, value) -> record.headers()
		.add(new RecordHeader(name, value == null ? new byte[0] : value.getBytes(StandardCharsets.UTF_8))));

	kafkaTemplate.send(record).get(properties.getProducerAckTimeoutMs(), TimeUnit.MILLISECONDS);
    }

    public long calculateBackoff(int retryCount) {
	double exponent = Math.max(0, retryCount - 1);
	double calculated = properties.getInitialDelayMs() * Math.pow(properties.getBackoffMultiplier(), exponent);
	return (long) Math.min(properties.getMaxBackoffMs(), Math.max(0, calculated));
    }

    private String toJson(Map<String, String> headers) {
	try {
	    return objectMapper.writeValueAsString(headers);
	} catch (JsonProcessingException ex) {
	    log.error("Could not serialize DLT Kafka headers", ex);
	    return "{}";
	}
    }

    private Map<String, String> readHeaders(String headersJson) {
	if (headersJson == null || headersJson.isBlank()) {
	    return Map.of();
	}
	try {
	    JsonNode node = objectMapper.readTree(headersJson);
	    Map<String, String> headers = new LinkedHashMap<>();
	    node.fields().forEachRemaining(entry -> headers.put(entry.getKey(), entry.getValue().asText()));
	    return headers;
	} catch (JsonProcessingException ex) {
	    log.warn("Could not deserialize persisted DLT headers", ex);
	    return Map.of();
	}
    }

    private String safeErrorMessage(Throwable error) {
	if (error == null) {
	    return "Unknown Kafka publish failure";
	}
	String message = error.getMessage();
	if (message == null || message.isBlank()) {
	    message = error.getClass().getSimpleName();
	}
	return message.length() <= 4000 ? message : message.substring(0, 4000);
    }
}
