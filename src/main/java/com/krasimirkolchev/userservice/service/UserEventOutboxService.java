package com.krasimirkolchev.userservice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krasimirkolchev.userservice.persistence.OutboxEvent;
import com.krasimirkolchev.userservice.persistence.OutboxEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
public class UserEventOutboxService {
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Autowired
    public UserEventOutboxService(OutboxEventRepository outboxEventRepository, ObjectMapper objectMapper) {
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void save(String aggregateId, String eventType, Object event) {
        try {
            String payload = objectMapper.writeValueAsString(event);

            OutboxEvent outboxEvent = new OutboxEvent(
                    aggregateId,
                    eventType,
                    payload
            );

            outboxEventRepository.saveAndFlush(outboxEvent);
        } catch (Exception ex) {
            log.error("Unable to create user outbox event", ex);
            throw new RuntimeException("Unable to create user outbox event", ex);
        }

    }

}
