package com.omseek.connection;
import java.util.ArrayList;
import java.util.Map;
import java.time.Instant;

import com.omseek.auth.account;
import com.omseek.auth.accountrepository;
import com.omseek.common.apiresponse;
import com.omseek.common.auditservice;
import com.omseek.notification.notificationservice;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class connectionservice {

    private final connectionrepository connectionRepository;
    private final accountrepository accountRepository;
    private final notificationservice notificationService;
    private final auditservice auditService;

    public connectionservice(connectionrepository connectionRepository,
                             accountrepository accountRepository,
                             notificationservice notificationService,
                             auditservice auditService) {
        this.connectionRepository = connectionRepository;
        this.accountRepository = accountRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    public apiresponse<connectionresponse> sendRequest(UUID addresseeId, UUID userId, HttpServletRequest httpRequest) {
        if (addresseeId.equals(userId)) {
            return apiresponse.error("Cannot send connection request to yourself");
        }

        var addresseeOpt = accountRepository.findById(addresseeId);
        if (addresseeOpt.isEmpty() || addresseeOpt.get().isBlocked() || addresseeOpt.get().isSuspended()) {
            return apiresponse.error("User not found");
        }

        var existing = connectionRepository.findByRequesterIdAndAddresseeId(userId, addresseeId);
        if (existing.isPresent()) {
            var conn = existing.get();
            if ("PENDING".equals(conn.getStatus())) {
                return apiresponse.error("Connection request already sent");
            }
            if ("ACCEPTED".equals(conn.getStatus())) {
                return apiresponse.error("Already connected");
            }
        }

        var reverse = connectionRepository.findByRequesterIdAndAddresseeId(addresseeId, userId);
        if (reverse.isPresent() && "PENDING".equals(reverse.get().getStatus())) {
            return apiresponse.error("This user has already sent you a request");
        }

        var connection = new connection();
        connection.setRequesterId(userId);
        connection.setAddresseeId(addresseeId);
        connection.setStatus("PENDING");
        connection.setRequestedAt(java.time.Instant.now());
        connectionRepository.save(connection);

        notificationService.createNotification(addresseeId, "CONNECTION_REQUEST",
                "New connection request",
                accountRepository.findById(userId).map(account::getFullName).orElse("Someone") + " wants to connect.",
                connection.getId(), "connection");

        auditService.log(userId, "SEND_CONNECTION_REQUEST", "connection", connection.getId(),
                null, Map.of("addresseeId", addresseeId), httpRequest);

        return apiresponse.ok(toResponse(connection), "Connection request sent");
    }

    @Transactional
    public apiresponse<connectionresponse> acceptRequest(UUID connectionId, UUID userId, HttpServletRequest httpRequest) {
        var connectionOpt = connectionRepository.findById(connectionId);
        if (connectionOpt.isEmpty()) {
            return apiresponse.error("Connection request not found");
        }

        var connection = connectionOpt.get();
        if (!connection.getAddresseeId().equals(userId)) {
            return apiresponse.error("Not authorized");
        }

        if (!"PENDING".equals(connection.getStatus())) {
            return apiresponse.error("Request is not pending");
        }

        connection.setStatus("ACCEPTED");
        connection.setRespondedAt(java.time.Instant.now());
        connectionRepository.save(connection);

        notificationService.createNotification(connection.getRequesterId(), "CONNECTION_ACCEPTED",
                "Connection request accepted",
                accountRepository.findById(userId).map(account::getFullName).orElse("Someone") + " accepted your connection request.",
                connection.getId(), "connection");

        auditService.log(userId, "ACCEPT_CONNECTION_REQUEST", "connection", connectionId,
                Map.of("status", "PENDING"), Map.of("status", "ACCEPTED"), httpRequest);

        return apiresponse.ok(toResponse(connection), "Connection accepted");
    }

    @Transactional
    public apiresponse<Void> rejectRequest(UUID connectionId, UUID userId, HttpServletRequest httpRequest) {
        var connectionOpt = connectionRepository.findById(connectionId);
        if (connectionOpt.isEmpty()) {
            return apiresponse.error("Connection request not found");
        }

        var connection = connectionOpt.get();
        if (!connection.getAddresseeId().equals(userId)) {
            return apiresponse.error("Not authorized");
        }

        if (!"PENDING".equals(connection.getStatus())) {
            return apiresponse.error("Request is not pending");
        }

        connection.setStatus("REJECTED");
        connection.setRespondedAt(java.time.Instant.now());
        connectionRepository.save(connection);

        auditService.log(userId, "REJECT_CONNECTION_REQUEST", "connection", connectionId,
                Map.of("status", "PENDING"), Map.of("status", "REJECTED"), httpRequest);

        return apiresponse.ok(null, "Connection request rejected");
    }

    @Transactional
    public apiresponse<Void> cancelRequest(UUID connectionId, UUID userId, HttpServletRequest httpRequest) {
        var connectionOpt = connectionRepository.findById(connectionId);
        if (connectionOpt.isEmpty()) {
            return apiresponse.error("Connection request not found");
        }

        var connection = connectionOpt.get();
        if (!connection.getRequesterId().equals(userId)) {
            return apiresponse.error("Not authorized");
        }

        if (!"PENDING".equals(connection.getStatus())) {
            return apiresponse.error("Request is not pending");
        }

        connection.setStatus("CANCELLED");
        connectionRepository.save(connection);

        auditService.log(userId, "CANCEL_CONNECTION_REQUEST", "connection", connectionId,
                Map.of("status", "PENDING"), Map.of("status", "CANCELLED"), httpRequest);

        return apiresponse.ok(null, "Connection request cancelled");
    }

    @Transactional
    public apiresponse<Void> removeConnection(UUID connectionId, UUID userId, HttpServletRequest httpRequest) {
        var connectionOpt = connectionRepository.findById(connectionId);
        if (connectionOpt.isEmpty()) {
            return apiresponse.error("Connection not found");
        }

        var connection = connectionOpt.get();
        if (!connection.getRequesterId().equals(userId) && !connection.getAddresseeId().equals(userId)) {
            return apiresponse.error("Not authorized");
        }

        if (!"ACCEPTED".equals(connection.getStatus())) {
            return apiresponse.error("Not an active connection");
        }

        connection.setStatus("REMOVED");
        connectionRepository.save(connection);

        auditService.log(userId, "REMOVE_CONNECTION", "connection", connectionId,
                Map.of("status", "ACCEPTED"), Map.of("status", "REMOVED"), httpRequest);

        return apiresponse.ok(null, "Connection removed");
    }

    public apiresponse<connectionlistresponse> getConnections(UUID userId, int page, int size) {
        var connections = connectionRepository.findByRequesterIdOrAddresseeIdAndStatus(userId, "ACCEPTED");
        var allResponses = connections.stream()
                .map(c -> toConnectionSummary(c, userId))
                .collect(Collectors.toList());
        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? 20 : Math.min(size, 50);
        int start = (int) Math.min((long) safePage * safeSize, allResponses.size());
        int end = Math.min(start + safeSize, allResponses.size());
        var responses = allResponses.subList(start, end);
        int totalPages = (int) Math.ceil(allResponses.size() / (double) safeSize);
        return apiresponse.ok(new connectionlistresponse(responses, safePage, safeSize, allResponses.size(), totalPages));
    }

    public apiresponse<connectionlistresponse> getPendingRequests(UUID userId, int page, int size) {
        var received = connectionRepository.findByAddresseeIdAndStatus(userId, "PENDING");
        var sent = connectionRepository.findByRequesterIdAndStatus(userId, "PENDING");

        var all = new ArrayList<connection>();
        all.addAll(received);
        all.addAll(sent);

        var allResponses = all.stream()
                .map(c -> toConnectionSummary(c, userId))
                .collect(Collectors.toList());
        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? 20 : Math.min(size, 50);
        int start = (int) Math.min((long) safePage * safeSize, allResponses.size());
        int end = Math.min(start + safeSize, allResponses.size());
        var responses = allResponses.subList(start, end);
        int totalPages = (int) Math.ceil(allResponses.size() / (double) safeSize);
        return apiresponse.ok(new connectionlistresponse(responses, safePage, safeSize, allResponses.size(), totalPages));
    }

    public apiresponse<List<connectionsuggestionresponse>> getSuggestions(UUID userId, int limit) {
        var connectedIds = connectionRepository.findByRequesterIdOrAddresseeIdAndStatus(userId, "ACCEPTED").stream()
                .map(c -> c.getRequesterId().equals(userId) ? c.getAddresseeId() : c.getRequesterId())
                .collect(Collectors.toSet());
        connectedIds.add(userId);

        var pendingIds = connectionRepository.findByRequesterIdOrAddresseeIdAndStatus(userId, "PENDING").stream()
                .map(c -> c.getRequesterId().equals(userId) ? c.getAddresseeId() : c.getRequesterId())
                .collect(Collectors.toSet());
        connectedIds.addAll(pendingIds);

        var suggestions = accountRepository.findByDeletedAtIsNull().stream()
                .filter(a -> !connectedIds.contains(a.getId()))
                .filter(a -> !a.isBlocked() && !a.isSuspended())
                .limit(limit)
                .map(a -> new connectionsuggestionresponse(
                        a.getId(),
                        a.getFullName(),
                        a.getHeadline(),
                        a.getProfilePictureId(),
                        a.getProfileSlug(),
                        getMutualConnectionCount(userId, a.getId())
                ))
                .collect(Collectors.toList());

        return apiresponse.ok(suggestions);
    }

    private int getMutualConnectionCount(UUID userId, UUID otherId) {
        var userConnections = connectionRepository.findByRequesterIdOrAddresseeIdAndStatus(userId, "ACCEPTED").stream()
                .map(c -> c.getRequesterId().equals(userId) ? c.getAddresseeId() : c.getRequesterId())
                .collect(Collectors.toSet());

        var otherConnections = connectionRepository.findByRequesterIdOrAddresseeIdAndStatus(otherId, "ACCEPTED").stream()
                .map(c -> c.getRequesterId().equals(otherId) ? c.getAddresseeId() : c.getRequesterId())
                .collect(Collectors.toSet());

        userConnections.retainAll(otherConnections);
        return userConnections.size();
    }

    private connectionresponse toResponse(connection connection) {
        var requesterOpt = accountRepository.findById(connection.getRequesterId());
        var addresseeOpt = accountRepository.findById(connection.getAddresseeId());

        return new connectionresponse(
                connection.getId(),
                connection.getRequesterId(),
                requesterOpt.map(account::getFullName).orElse(null),
                requesterOpt.map(account::getProfilePictureId).orElse(null),
                connection.getAddresseeId(),
                addresseeOpt.map(account::getFullName).orElse(null),
                addresseeOpt.map(account::getProfilePictureId).orElse(null),
                connection.getStatus(),
                connection.getRequestedAt(),
                connection.getRespondedAt()
        );
    }

    private connectionsummary toConnectionSummary(connection connection, UUID currentUserId) {
        var otherId = connection.getRequesterId().equals(currentUserId) ? connection.getAddresseeId() : connection.getRequesterId();
        var otherOpt = accountRepository.findById(otherId);

        return new connectionsummary(
                connection.getId(),
                otherId,
                otherOpt.map(account::getFullName).orElse(null),
                otherOpt.map(account::getHeadline).orElse(null),
                otherOpt.map(account::getProfilePictureId).orElse(null),
                otherOpt.map(account::getProfileSlug).orElse(null),
                connection.getStatus(),
                connection.getRequesterId().equals(currentUserId) ? "SENT" : "RECEIVED",
                connection.getRequestedAt(),
                connection.getRespondedAt()
        );
    }

    public record connectionresponse(
            UUID id,
            UUID requesterId,
            String requesterName,
            UUID requesterProfilePictureId,
            UUID addresseeId,
            String addresseeName,
            UUID addresseeProfilePictureId,
            String status,
            Instant requestedAt,
            Instant respondedAt
    ) {}

    public record connectionsummary(
            UUID id,
            UUID userId,
            String userName,
            String userHeadline,
            UUID userProfilePictureId,
            String userProfileSlug,
            String status,
            String direction,
            Instant requestedAt,
            Instant respondedAt
    ) {}

    public record connectionlistresponse(
            List<connectionsummary> connections,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record connectionsuggestionresponse(
            UUID id,
            String fullName,
            String headline,
            UUID profilePictureId,
            String profileSlug,
            int mutualConnections
    ) {}
}
