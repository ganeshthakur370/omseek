package com.omseek.messaging;
import com.omseek.block.block;

import com.omseek.auth.account;
import com.omseek.auth.accountrepository;
import com.omseek.block.blockrepository;
import com.omseek.common.apiresponse;
import com.omseek.common.auditservice;
import com.omseek.media.mediafile;
import com.omseek.media.mediafilerepository;
import com.omseek.notification.notificationservice;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class messagingservice {

    private final conversationrepository conversationRepository;
    private final conversationparticipantrepository participantRepository;
    private final messagerepository messageRepository;
    private final accountrepository accountRepository;
    private final blockrepository blockRepository;
    private final mediafilerepository mediaFileRepository;
    private final notificationservice notificationService;
    private final auditservice auditService;

    public messagingservice(conversationrepository conversationRepository,
                            conversationparticipantrepository participantRepository,
                            messagerepository messageRepository,
                            accountrepository accountRepository,
                            blockrepository blockRepository,
                            mediafilerepository mediaFileRepository,
                            notificationservice notificationService,
                            auditservice auditService) {
        this.conversationRepository = conversationRepository;
        this.participantRepository = participantRepository;
        this.messageRepository = messageRepository;
        this.accountRepository = accountRepository;
        this.blockRepository = blockRepository;
        this.mediaFileRepository = mediaFileRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    public apiresponse<conversationlistresponse> getConversations(UUID userId, int page, int size) {
        var conversations = conversationRepository.findByParticipantId(userId);
        var allResponses = conversations.stream()
                .map(c -> toConversationSummary(c, userId))
                .collect(Collectors.toList());
        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? 20 : Math.min(size, 50);
        int start = (int) Math.min((long) safePage * safeSize, allResponses.size());
        int end = Math.min(start + safeSize, allResponses.size());
        var responses = allResponses.subList(start, end);
        int totalPages = (int) Math.ceil(allResponses.size() / (double) safeSize);
        return apiresponse.ok(new conversationlistresponse(responses, safePage, safeSize, allResponses.size(), totalPages));
    }

    public apiresponse<conversationresponse> getConversation(UUID conversationId, UUID userId) {
        var conversationOpt = conversationRepository.findByIdAndParticipantsUserId(conversationId, userId);
        if (conversationOpt.isEmpty()) {
            return apiresponse.error("Conversation not found");
        }

        var conversation = conversationOpt.get();
        var participants = participantRepository.findActiveByConversationId(conversationId);
        var participantResponses = participants.stream()
                .map(p -> toParticipantResponse(p))
                .collect(Collectors.toList());

        return apiresponse.ok(new conversationresponse(
                conversation.getId(),
                conversation.isGroup(),
                conversation.getGroupName(),
                conversation.getGroupImageId(),
                participantResponses,
                conversation.getCreatedAt(),
                conversation.getUpdatedAt()
        ));
    }

    @Transactional
    public apiresponse<conversationresponse> createConversation(conversationcreaterequest request, UUID userId, HttpServletRequest httpRequest) {
        if (request.participantIds() == null || request.participantIds().isEmpty()) {
            return apiresponse.error("At least one participant required");
        }

        if (request.participantIds().contains(userId)) {
            return apiresponse.error("Cannot include yourself");
        }

        var participantAccounts = accountRepository.findAllById(request.participantIds());
        if (participantAccounts.size() != request.participantIds().size()) {
            return apiresponse.error("Some participants not found");
        }

        var blockedIds = blockRepository.findByBlockerId(userId).stream()
                .map(block::getBlockedId)
                .collect(Collectors.toSet());
        blockedIds.addAll(blockRepository.findByBlockedId(userId).stream()
                .map(block::getBlockerId)
                .collect(Collectors.toSet()));

        for (var account : participantAccounts) {
            if (blockedIds.contains(account.getId()) || account.isBlocked() || account.isSuspended()) {
                return apiresponse.error("Cannot create conversation with blocked or suspended user");
            }
        }

        var conversation = new conversation();
        conversation.setGroup(request.participantIds().size() > 1);
        conversation.setGroupName(request.groupName());
        conversation.setCreatedBy(userId);
        conversationRepository.save(conversation);

        var allParticipants = new java.util.ArrayList<UUID>(request.participantIds());
        allParticipants.add(userId);

        for (var participantId : allParticipants) {
            var participant = new conversationparticipant();
            participant.setConversationId(conversation.getId());
            participant.setUserId(participantId);
            participant.setJoinedAt(Instant.now());
            participantRepository.save(participant);
        }

        auditService.log(userId, "CREATE_CONVERSATION", "conversation", conversation.getId(),
                null, Map.of("isGroup", conversation.isGroup(), "participantCount", allParticipants.size()), httpRequest);

        return apiresponse.ok(toConversationResponse(conversation, allParticipants), "Conversation created");
    }

    @Transactional
    public apiresponse<messageresponse> sendMessage(UUID conversationId, messagerequest request, UUID userId, HttpServletRequest httpRequest) {
        if ((request.content() == null || request.content().isBlank()) && request.fileId() == null) {
            return apiresponse.error("Write a message or attach a file");
        }
        if (request.fileId() != null) {
            var file = mediaFileRepository.findById(request.fileId()).orElse(null);
            if (file == null || !file.getUploadedBy().equals(userId) || file.getDeletedAt() != null) {
                return apiresponse.error("Attachment was not found or is not yours");
            }
        }
        var participantOpt = participantRepository.findByConversationIdAndUserId(conversationId, userId);
        if (participantOpt.isEmpty() || participantOpt.get().getLeftAt() != null) {
            return apiresponse.error("Not a participant in this conversation");
        }

        var conversationOpt = conversationRepository.findById(conversationId);
        if (conversationOpt.isEmpty()) {
            return apiresponse.error("Conversation not found");
        }

        var otherParticipants = participantRepository.findActiveByConversationId(conversationId).stream()
                .filter(p -> !p.getUserId().equals(userId))
                .collect(Collectors.toList());

        for (var p : otherParticipants) {
            if (blockRepository.existsByBlockerIdAndBlockedId(p.getUserId(), userId) ||
                    blockRepository.existsByBlockerIdAndBlockedId(userId, p.getUserId())) {
                return apiresponse.error("Cannot send message to blocked user");
            }
        }

        var message = new message();
        message.setConversationId(conversationId);
        message.setSenderId(userId);
        message.setContent(request.content() == null ? "" : request.content().trim());
        message.setMessageType(request.messageType() != null ? request.messageType() : "TEXT");
        message.setFileId(request.fileId());
        message.setReplyToId(request.replyToId());
        messageRepository.save(message);

        conversationOpt.get().setUpdatedAt(Instant.now());
        conversationRepository.save(conversationOpt.get());

        for (var p : otherParticipants) {
            notificationService.createNotification(p.getUserId(), "NEW_MESSAGE",
                    "New message",
                    accountRepository.findById(userId).map(account::getFullName).orElse("Someone") + " sent you a message.",
                    message.getId(), "message");
        }

        auditService.log(userId, "SEND_MESSAGE", "message", message.getId(),
                null, Map.of("conversationId", conversationId, "messageType", message.getMessageType()), httpRequest);

        return apiresponse.ok(toMessageResponse(message, userId), "Message sent");
    }

    public apiresponse<messagelistresponse> getMessages(UUID conversationId, UUID userId, int page, int size) {
        var participantOpt = participantRepository.findByConversationIdAndUserId(conversationId, userId);
        if (participantOpt.isEmpty() || participantOpt.get().getLeftAt() != null) {
            return apiresponse.error("Not a participant in this conversation");
        }

        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? 20 : Math.min(size, 50);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by("createdAt").descending());
        var messages = messageRepository.findByConversationIdAndDeletedFalseOrderByCreatedAtDesc(conversationId, pageable);

        var responses = messages.getContent().stream()
                .map(m -> toMessageResponse(m, userId))
                .collect(Collectors.toList());

        return apiresponse.ok(new messagelistresponse(responses, messages.getNumber(), messages.getSize(), messages.getTotalElements(), messages.getTotalPages()));
    }

    @Transactional
    public apiresponse<Void> markAsRead(UUID conversationId, UUID userId, HttpServletRequest httpRequest) {
        var participantOpt = participantRepository.findByConversationIdAndUserId(conversationId, userId);
        if (participantOpt.isEmpty()) {
            return apiresponse.error("Not a participant");
        }

        var participant = participantOpt.get();
        participant.setLastReadAt(Instant.now());
        participantRepository.save(participant);

        return apiresponse.ok(null, "Marked as read");
    }

    @Transactional
    public apiresponse<messageresponse> editMessage(UUID messageId, UUID conversationId, messagerequest request, UUID userId, HttpServletRequest httpRequest) {
        var messageOpt = messageRepository.findByIdAndConversationId(messageId, conversationId);
        if (messageOpt.isEmpty() || messageOpt.get().isDeleted()) {
            return apiresponse.error("Message not found");
        }

        var message = messageOpt.get();
        if (!message.getSenderId().equals(userId)) {
            return apiresponse.error("Only the sender can edit this message");
        }

        message.setContent(request.content());
        message.setEdited(true);
        messageRepository.save(message);

        auditService.log(userId, "EDIT_MESSAGE", "message", messageId,
                Map.of("content", message.getContent()), Map.of("content", request.content()), httpRequest);

        return apiresponse.ok(toMessageResponse(message, userId), "Message edited");
    }

    @Transactional
    public apiresponse<Void> deleteMessage(UUID messageId, UUID conversationId, UUID userId, HttpServletRequest httpRequest) {
        var messageOpt = messageRepository.findByIdAndConversationId(messageId, conversationId);
        if (messageOpt.isEmpty()) {
            return apiresponse.error("Message not found");
        }

        var message = messageOpt.get();
        if (!message.getSenderId().equals(userId)) {
            return apiresponse.error("Only the sender can delete this message");
        }

        message.setDeleted(true);
        messageRepository.save(message);

        auditService.log(userId, "DELETE_MESSAGE", "message", messageId,
                Map.of("deleted", false), Map.of("deleted", true), httpRequest);

        return apiresponse.ok(null, "Message deleted");
    }

    @Transactional
    public apiresponse<Void> leaveConversation(UUID conversationId, UUID userId, HttpServletRequest httpRequest) {
        var participantOpt = participantRepository.findByConversationIdAndUserId(conversationId, userId);
        if (participantOpt.isEmpty()) {
            return apiresponse.error("Not a participant");
        }

        var participant = participantOpt.get();
        participant.setLeftAt(Instant.now());
        participantRepository.save(participant);

        auditService.log(userId, "LEAVE_CONVERSATION", "conversation", conversationId,
                null, null, httpRequest);

        return apiresponse.ok(null, "Left conversation");
    }

    public apiresponse<Long> getUnreadCount(UUID userId) {
        var conversations = conversationRepository.findByParticipantId(userId);
        long count = 0;
        for (var c : conversations) {
            var participantOpt = participantRepository.findByConversationIdAndUserId(c.getId(), userId);
            if (participantOpt.isPresent()) {
                var participant = participantOpt.get();
                if (participant.getLastReadAt() != null) {
                    count += messageRepository.countByConversationIdAndDeletedFalseAndCreatedAtAfter(c.getId(), participant.getLastReadAt());
                } else {
                    count += messageRepository.countByConversationIdAndDeletedFalse(c.getId());
                }
            }
        }
        return apiresponse.ok(count);
    }

    private conversationresponse toConversationResponse(conversation conversation, List<UUID> participantIds) {
        var participants = participantRepository.findByConversationId(conversation.getId());
        var participantResponses = participants.stream()
                .map(this::toParticipantResponse)
                .collect(Collectors.toList());

        return new conversationresponse(
                conversation.getId(),
                conversation.isGroup(),
                conversation.getGroupName(),
                conversation.getGroupImageId(),
                participantResponses,
                conversation.getCreatedAt(),
                conversation.getUpdatedAt()
        );
    }

    private conversationsummary toConversationSummary(conversation conversation, UUID currentUserId) {
        var participants = participantRepository.findActiveByConversationId(conversation.getId());
        var otherParticipants = participants.stream()
                .filter(p -> !p.getUserId().equals(currentUserId))
                .collect(Collectors.toList());

        var otherAccounts = accountRepository.findAllById(otherParticipants.stream().map(conversationparticipant::getUserId).collect(Collectors.toList()));

        String name;
        UUID imageId;
        if (conversation.isGroup()) {
            name = conversation.getGroupName() != null ? conversation.getGroupName() : "Group chat";
            imageId = conversation.getGroupImageId();
        } else if (!otherAccounts.isEmpty()) {
            var other = otherAccounts.get(0);
            name = other.getFullName();
            imageId = other.getProfilePictureId();
        } else {
            name = "Unknown";
            imageId = null;
        }

        return new conversationsummary(
                conversation.getId(),
                conversation.isGroup(),
                name,
                imageId,
                conversation.getUpdatedAt()
        );
    }

    private participantresponse toParticipantResponse(conversationparticipant participant) {
        var accountOpt = accountRepository.findById(participant.getUserId());
        return new participantresponse(
                participant.getUserId(),
                accountOpt.map(account::getFullName).orElse(null),
                accountOpt.map(account::getProfilePictureId).orElse(null),
                accountOpt.map(account::getProfileSlug).orElse(null),
                participant.isMuted(),
                participant.getLastReadAt(),
                participant.getJoinedAt()
        );
    }

    private messageresponse toMessageResponse(message message, UUID currentUserId) {
        var senderOpt = accountRepository.findById(message.getSenderId());
        Optional<mediafile> fileOpt = message.getFileId() != null
                ? mediaFileRepository.findById(message.getFileId())
                : Optional.empty();

        return new messageresponse(
                message.getId(),
                message.getConversationId(),
                message.getSenderId(),
                senderOpt.map(account::getFullName).orElse(null),
                senderOpt.map(account::getProfilePictureId).orElse(null),
                message.getContent(),
                message.getMessageType(),
                message.getFileId(),
                fileOpt.map(mediafile::getFilePath).orElse(null),
                fileOpt.map(mediafile::getMimeType).orElse(null),
                message.getReplyToId(),
                message.isEdited(),
                message.getCreatedAt(),
                message.getUpdatedAt()
        );
    }

    public record conversationcreaterequest(
            List<UUID> participantIds,
            String groupName
    ) {}

    public record messagerequest(
            String content,
            String messageType,
            UUID fileId,
            UUID replyToId
    ) {}

    public record conversationresponse(
            UUID id,
            boolean isGroup,
            String groupName,
            UUID groupImageId,
            List<participantresponse> participants,
            Instant createdAt,
            Instant updatedAt
        ) {}

    public record conversationsummary(
            UUID id,
            boolean isGroup,
            String name,
            UUID imageId,
            Instant updatedAt
        ) {}

    public record participantresponse(
            UUID userId,
            String userName,
            UUID userProfilePictureId,
            String userProfileSlug,
            boolean muted,
            Instant lastReadAt,
            Instant joinedAt
        ) {}

    public record messageresponse(
            UUID id,
            UUID conversationId,
            UUID senderId,
            String senderName,
            UUID senderProfilePictureId,
            String content,
            String messageType,
            UUID fileId,
            String filePath,
            String fileMimeType,
            UUID replyToId,
            boolean edited,
            Instant createdAt,
            Instant updatedAt
        ) {}

    public record conversationlistresponse(
            List<conversationsummary> conversations,
            int page,
            int size,
            long totalElements,
            int totalPages
        ) {}

    public record messagelistresponse(
            List<messageresponse> messages,
            int page,
            int size,
            long totalElements,
            int totalPages
        ) {}
}
