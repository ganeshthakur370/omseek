package com.omseek.connection;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.omseek.common.apiresponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/user")
public class connectioncontroller {

    private final connectionservice connectionService;

    public connectioncontroller(connectionservice connectionService) {
        this.connectionService = connectionService;
    }

    @PostMapping("/connections")
    public ResponseEntity<apiresponse<connectionservice.connectionresponse>> sendRequest(
            @RequestParam UUID addresseeId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = connectionService.sendRequest(addresseeId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @PatchMapping("/connections/{connectionId}/accept")
    public ResponseEntity<apiresponse<connectionservice.connectionresponse>> acceptRequest(
            @PathVariable UUID connectionId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = connectionService.acceptRequest(connectionId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PatchMapping("/connections/{connectionId}/reject")
    public ResponseEntity<apiresponse<Void>> rejectRequest(
            @PathVariable UUID connectionId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = connectionService.rejectRequest(connectionId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PatchMapping("/connections/{connectionId}/cancel")
    public ResponseEntity<apiresponse<Void>> cancelRequest(
            @PathVariable UUID connectionId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = connectionService.cancelRequest(connectionId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @DeleteMapping("/connections/{connectionId}")
    public ResponseEntity<apiresponse<Void>> removeConnection(
            @PathVariable UUID connectionId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = connectionService.removeConnection(connectionId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @GetMapping("/connections")
    public ResponseEntity<apiresponse<connectionservice.connectionlistresponse>> getConnections(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var response = connectionService.getConnections(userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/connections/pending")
    public ResponseEntity<apiresponse<connectionservice.connectionlistresponse>> getPendingRequests(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var response = connectionService.getPendingRequests(userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/connections/suggestions")
    public ResponseEntity<apiresponse<List<connectionservice.connectionsuggestionresponse>>> getSuggestions(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "10") int limit) {
        var response = connectionService.getSuggestions(userId, Math.min(limit, 20));
        return ResponseEntity.ok(response);
    }
}