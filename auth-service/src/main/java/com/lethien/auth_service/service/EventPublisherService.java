package com.lethien.auth_service.service;

import com.lethien.common_lib.constant.KafkaTopics;
import com.lethien.common_lib.event.AccountCreatedEvent;
import com.lethien.common_lib.event.EmailChangeCancelledEvent;
import com.lethien.common_lib.event.EmailChangeConfirmedEvent;
import com.lethien.common_lib.event.EmailChangeRequestedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.CompletableFuture;

/**
 * EventPublisherService — publishes domain events to Kafka topics.
 *
 * Mọi event chỉ được gửi SAU KHI transaction của caller COMMIT thành công.
 * Nếu transaction rollback (lỗi unique lúc commit, exception sau khi gọi publish...) thì event KHÔNG được gửi,
 * nên consumer không bao giờ nhận event cho một dữ liệu không tồn tại.
 *
 * Nếu đang không có transaction thì gửi ngay.
 *
 * Giới hạn còn lại: commit xong mà Kafka lỗi thì event bị mất (không có retry).
 * Cách xử lý đúng là Outbox Pattern, sẽ làm ở đợt độ tin cậy cho Kafka.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EventPublisherService {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    /**
     * Partition key = accountId → mọi event của cùng một account vào cùng một partition, giữ đúng thứ tự.
     */
    public void publishAccountCreatedEvent(AccountCreatedEvent event) {
        publishAfterCommit(
                "AccountCreatedEvent",
                KafkaTopics.ACCOUNT_CREATED,
                event.getAccountId().toString(),
                event,
                "Account is saved but User Service will NOT create the profile. "
                        + "Manual recovery needed: re-publish for accountId=" + event.getAccountId());
    }

    public void publishEmailChangeRequestedEvent(EmailChangeRequestedEvent event) {
        publishAfterCommit("EmailChangeRequestedEvent", KafkaTopics.EMAIL_CHANGE_REQUESTED,
                event.getAccountId().toString(), event, null);
    }

    public void publishEmailChangeConfirmedEvent(EmailChangeConfirmedEvent event) {
        publishAfterCommit("EmailChangeConfirmedEvent", KafkaTopics.EMAIL_CHANGE_CONFIRMED,
                event.getAccountId().toString(), event,
                "User Service will NOT sync the new email for accountId=" + event.getAccountId());
    }

    public void publishEmailChangeCancelledEvent(EmailChangeCancelledEvent event) {
        publishAfterCommit("EmailChangeCancelledEvent", KafkaTopics.EMAIL_CHANGE_CANCELLED,
                event.getAccountId().toString(), event, null);
    }

    // ============================================
    // INTERNAL
    // ============================================

    /**
     * Gửi event sau khi transaction hiện tại commit; gửi ngay nếu không có transaction.
     *
     * Bên trong afterCommit, exception KHÔNG được thoát ra ngoài: Spring sẽ ném nó về caller
     * của commit, và client sẽ nhận 500 dù dữ liệu đã được lưu. Vì vậy mọi lỗi đều chỉ được log.
     */
    private void publishAfterCommit(String eventName, String topic, String key, Object event, String failureNote) {
        Runnable publish = () -> {
            try {
                kafkaTemplate.send(topic, key, event).whenComplete((result, ex) -> {
                    if (ex == null) {
                        log.info("{} published: topic={}, partition={}, offset={}", eventName, topic,
                                result.getRecordMetadata().partition(), result.getRecordMetadata().offset());
                    } else {
                        logFailure(eventName, key, failureNote, ex);
                    }
                });
            } catch (Exception e) {
                logFailure(eventName, key, failureNote, e);
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publish.run();
                }
            });
        } else {
            publish.run();
        }
    }

    private void logFailure(String eventName, String key, String failureNote, Throwable error) {
        if (failureNote != null) {
            log.error("CRITICAL — Failed to publish {}: key={}, error={}. {}",
                    eventName, key, error.getMessage(), failureNote, error);
        } else {
            log.error("Failed to publish {}: key={}, error={}", eventName, key, error.getMessage(), error);
        }
    }
}
