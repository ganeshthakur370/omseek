package com.omseek.notification;

import com.omseek.common.apiresponse;
import com.omseek.common.auditservice;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class notificationservice {

    private final notificationrepository notificationRepository;
    private final auditservice auditService;

    public notificationservice(notificationrepository notificationRepository, auditservice auditService) {
        this.notificationRepository = notificationRepository;
        this.auditService = auditService;
    }

    public void createNotification(UUID userId, String type, String title, String body,
                                   UUID referenceId, String referenceType) {
        try {
            var notification = new notification();
            notification.setUserId(userId);
            notification.setType(type);
            notification.setTitle(title);
            notification.setBody(body);
            notification.setReferenceId(referenceId);
            notification.setReferenceType(referenceType);
            notification.setRead(false);
            notificationRepository.save(notification);
        } catch (Exception e) {
                                                            
        }
    }

    public apiresponse<notificationlistresponse> getNotifications(UUID userId, int page, int size) {
        var pageable = org.springframework.data.domain.PageRequest.of(page, Math.min(size, 50),
                org.springframework.data.domain.Sort.by("createdAt").descending());
        var notifications = notificationRepository.findByUserId(userId, pageable);
        var responses = notifications.getContent().stream().map(this::toResponse).collect(Collectors.toList());
        return apiresponse.ok(new notificationlistresponse(
                responses,
                notifications.getNumber(),
                notifications.getSize(),
                notifications.getTotalElements(),
                notifications.getTotalPages()
        ));
    }

    public apiresponse<Long> getUnreadCount(UUID userId) {
        long count = notificationRepository.countByUserIdAndReadFalse(userId);
        return apiresponse.ok(count);
    }

    @Transactional
    public apiresponse<Void> markAsRead(UUID userId, UUID notificationId, HttpServletRequest request) {
        var opt = notificationRepository.findByIdAndUserId(notificationId, userId);
        if (opt.isEmpty()) {
            return apiresponse.error("Notification not found");
        }

        var notification = opt.get();
        notification.setRead(true);
        notificationRepository.save(notification);

        return apiresponse.ok(null, "Notification marked as read");
    }

    @Transactional
    public apiresponse<Void> markAllAsRead(UUID userId, HttpServletRequest request) {
        notificationRepository.markAllAsRead(userId);
        return apiresponse.ok(null, "All notifications marked as read");
    }

    private notificationresponse toResponse(notification notification) {
        return new notificationresponse(
                notification.getId(),
                notification.getType(),
                notification.getTitle(),
                notification.getBody(),
                notification.getReferenceId(),
                notification.getReferenceType(),
                notification.isRead(),
                notification.getCreatedAt()
        );
    }

    public record notificationlistresponse(
            List<notificationresponse> notifications,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record notificationresponse(
            UUID id,
            String type,
            String title,
            String body,
            UUID referenceId,
            String referenceType,
            boolean read,
            Instant createdAt
    ) {}
}