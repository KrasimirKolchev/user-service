package com.krasimirkolchev.userservice.messaging;

import com.krasimirkolchev.userservice.persistence.OutboxEvent;
import com.krasimirkolchev.userservice.persistence.OutboxEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Slf4j
@Service
public class OutboxEventStatusService {
    @Value("${outbox.publisher.max-attempts}")
    private int maxAttempts;
    private final OutboxEventRepository outboxEventRepository;

    @Autowired
    public OutboxEventStatusService(OutboxEventRepository outboxEventRepository) {
        this.outboxEventRepository = outboxEventRepository;
    }

    @Transactional
    public void markPublished(OutboxEvent event) {
        OutboxEvent current = outboxEventRepository.findById(event.getId())
                .orElseThrow();

        current.setPublished(true);
        current.setProcessing(false);
        current.setPublishedAt(Instant.now());

        outboxEventRepository.saveAndFlush(current);
        log.info("Marked Published user outbox event id:{}, published:{}, processing:{}, retryCount:{}, publishedAt:{}",
                current.getId(),
                current.isPublished(),
                current.isProcessing(),
                current.getRetryCount(),
                current.getPublishedAt()
        );
    }

    @Transactional
    public void resetProcessing(OutboxEvent event) {
        OutboxEvent current = outboxEventRepository.findById(event.getId())
                .orElseThrow();

        int retryCount = current.getRetryCount() + 1;

        current.setProcessing(false);
        current.setRetryCount(retryCount);

        if (retryCount >= maxAttempts) {
            current.setFailed(true);
            current.setFailureReason("Maximum user outbox publishing attempts exceeded");

            log.error("Outbox user event permanently failed: id:{}, retryCount:{}, reason:{}",
                    current.getId(),
                    current.getRetryCount(),
                    current.getFailureReason()
            );
        } else {
            log.warn("Outbox user event will be retried: id:{}, retryCount:{}/3",
                    current.getId(),
                    current.getRetryCount()
            );
        }

        outboxEventRepository.saveAndFlush(current);
    }

    @Transactional
    public void markAsFailed(OutboxEvent event, String reason) {
        OutboxEvent current = outboxEventRepository.findById(event.getId())
                .orElseThrow();

        current.setProcessing(false);
        current.setFailed(true);
        current.setFailureReason(reason);

        outboxEventRepository.saveAndFlush(current);
        log.info("Marked user outbox event failed: id:{}, published:{}, processing:{}, failed:{}, retryCount:{}",
                current.getId(),
                current.isPublished(),
                current.isProcessing(),
                current.isFailed(),
                current.getRetryCount()
        );
    }
}
