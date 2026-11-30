package com.omseek.messaging;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.omseek.common.apiresponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.UUID;

@RestController
@RequestMapping("/user")
public class messagingcontroller {

    private final messagingservice messagingService;

    public messagingcontroller(messagingservice messagingService) {
        this.messagingService = messagingService;
    }

    @GetMapping("/conversations")
    public ResponseEntity<apiresponse<messagingservice.conversationlistresponse>> getConversations(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var response = messagingService.getConversations(userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/conversations/{conversationId}")
    public ResponseEntity<apiresponse<messagingservice.conversationresponse>> getConversation(
            @PathVariable UUID conversationId,
            @AuthenticationPrincipal UUID userId) {
        var response = messagingService.getConversation(conversationId, userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @PostMapping("/conversations")
    public ResponseEntity<apiresponse<messagingservice.conversationresponse>> createConversation(
            @Valid @RequestBody messagingservice.conversationcreaterequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = messagingService.createConversation(request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @PostMapping("/conversations/{conversationId}/messages")
    public ResponseEntity<apiresponse<messagingservice.messageresponse>> sendMessage(
            @PathVariable UUID conversationId,
            @Valid @RequestBody messagingservice.messagerequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = messagingService.sendMessage(conversationId, request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @GetMapping("/conversations/{conversationId}/messages")
    public ResponseEntity<apiresponse<messagingservice.messagelistresponse>> getMessages(
            @PathVariable UUID conversationId,
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        var response = messagingService.getMessages(conversationId, userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/conversations/{conversationId}/read")
    public ResponseEntity<apiresponse<Void>> markAsRead(
            @PathVariable UUID conversationId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = messagingService.markAsRead(conversationId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PatchMapping("/messages/{messageId}")
    public ResponseEntity<apiresponse<messagingservice.messageresponse>> editMessage(
            @PathVariable UUID messageId,
            @RequestParam UUID conversationId,
            @Valid @RequestBody messagingservice.messagerequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = messagingService.editMessage(messageId, conversationId, request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @DeleteMapping("/messages/{messageId}")
    public ResponseEntity<apiresponse<Void>> deleteMessage(
            @PathVariable UUID messageId,
            @RequestParam UUID conversationId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = messagingService.deleteMessage(messageId, conversationId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/conversations/{conversationId}/leave")
    public ResponseEntity<apiresponse<Void>> leaveConversation(
            @PathVariable UUID conversationId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = messagingService.leaveConversation(conversationId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @GetMapping("/conversations/unread-count")
    public ResponseEntity<apiresponse<Long>> getUnreadCount(
            @AuthenticationPrincipal UUID userId) {
        var response = messagingService.getUnreadCount(userId);
        return ResponseEntity.ok(response);
    }
}