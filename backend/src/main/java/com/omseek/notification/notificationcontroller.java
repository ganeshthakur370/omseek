package com.omseek.notification;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.omseek.common.apiresponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.UUID;

@RestController
@RequestMapping("/user")
public class notificationcontroller {

    private final notificationservice notificationService;

    public notificationcontroller(notificationservice notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/notifications")
    public ResponseEntity<apiresponse<notificationservice.notificationlistresponse>> getNotifications(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var response = notificationService.getNotifications(userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/notifications/unread-count")
    public ResponseEntity<apiresponse<Long>> getUnreadCount(
            @AuthenticationPrincipal UUID userId) {
        var response = notificationService.getUnreadCount(userId);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/notifications/{notificationId}/read")
    public ResponseEntity<apiresponse<Void>> markAsRead(
            @PathVariable UUID notificationId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = notificationService.markAsRead(userId, notificationId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @PatchMapping("/notifications/read-all")
    public ResponseEntity<apiresponse<Void>> markAllAsRead(
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = notificationService.markAllAsRead(userId, httpRequest);
        return ResponseEntity.ok(response);
    }
}