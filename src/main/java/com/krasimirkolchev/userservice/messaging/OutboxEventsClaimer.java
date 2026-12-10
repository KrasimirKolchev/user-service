package com.krasimirkolchev.userservice.messaging;

import com.krasimirkolchev.userservice.persistence.OutboxEvent;
import com.krasimirkolchev.userservice.persistence.OutboxEventRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class OutboxEventsClaimer {
    private final OutboxEventRepository outboxEventRepository;

    @Autowired
    public OutboxEventsClaimer(OutboxEventRepository outboxEventRepository) {
        this.outboxEventRepository = outboxEventRepository;
    }

    @Transactional
    public List<OutboxEvent> claimEvents() {
        List<OutboxEvent> events = outboxEventRepository
                .findTop100ByPublishedFalseAndFailedFalseAndProcessingFalseOrderByCreatedAtAsc();
        for (OutboxEvent event : events) {
            event.setProcessing(true);
        }
        outboxEventRepository.saveAllAndFlush(events);
        return events;
    }
}
