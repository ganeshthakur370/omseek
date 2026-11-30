package com.omseek.block;

import com.omseek.auth.account;
import com.omseek.auth.accountrepository;
import com.omseek.common.apiresponse;
import com.omseek.common.auditservice;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class blockservice {

    private final blockrepository blockRepository;
    private final accountrepository accountRepository;
    private final auditservice auditService;

    public blockservice(blockrepository blockRepository,
                        accountrepository accountRepository,
                        auditservice auditService) {
        this.blockRepository = blockRepository;
        this.accountRepository = accountRepository;
        this.auditService = auditService;
    }

    @Transactional
    public apiresponse<blockresponse> blockUser(UUID blockedId, UUID userId, HttpServletRequest httpRequest) {
        if (blockedId.equals(userId)) {
            return apiresponse.error("Cannot block yourself");
        }

        var blockedOpt = accountRepository.findById(blockedId);
        if (blockedOpt.isEmpty()) {
            return apiresponse.error("User not found");
        }

        if (blockRepository.existsByBlockerIdAndBlockedId(userId, blockedId)) {
            return apiresponse.error("Already blocked");
        }

        var block = new block();
        block.setBlockerId(userId);
        block.setBlockedId(blockedId);
        blockRepository.save(block);

        auditService.log(userId, "BLOCK_USER", "block", block.getId(),
                null, Map.of("blockedId", blockedId), httpRequest);

        return apiresponse.ok(toResponse(block, blockedOpt.get()), "User blocked");
    }

    @Transactional
    public apiresponse<Void> unblockUser(UUID blockedId, UUID userId, HttpServletRequest httpRequest) {
        var blockOpt = blockRepository.findByBlockerIdAndBlockedId(userId, blockedId);
        if (blockOpt.isEmpty()) {
            return apiresponse.error("Not blocked");
        }

        blockRepository.delete(blockOpt.get());

        auditService.log(userId, "UNBLOCK_USER", "block", blockOpt.get().getId(),
                Map.of("blockedId", blockedId), null, httpRequest);

        return apiresponse.ok(null, "User unblocked");
    }

    public apiresponse<blocklistresponse> getBlockedUsers(UUID userId, int page, int size) {
        var blocks = blockRepository.findByBlockerId(userId);
        var responses = blocks.stream()
                .map(b -> {
                    var blockedOpt = accountRepository.findById(b.getBlockedId());
                    return new blocksummary(
                            b.getBlockedId(),
                            blockedOpt.map(account::getFullName).orElse(null),
                            blockedOpt.map(account::getHeadline).orElse(null),
                            blockedOpt.map(account::getProfilePictureId).orElse(null),
                            blockedOpt.map(account::getProfileSlug).orElse(null),
                            b.getCreatedAt()
                    );
                })
                .collect(Collectors.toList());

        int safePage = Math.max(page, 0);
        int safeSize = Math.max(1, Math.min(size, 100));
        int start = Math.min(safePage * safeSize, responses.size());
        int end = Math.min(start + safeSize, responses.size());
        List<blocksummary> pageItems = responses.subList(start, end);
        int totalPages = (int) Math.ceil((double) responses.size() / safeSize);
        return apiresponse.ok(new blocklistresponse(pageItems, safePage, safeSize, responses.size(), totalPages));
    }

    private blockresponse toResponse(block block, account blocked) {
        return new blockresponse(
                block.getId(),
                block.getBlockerId(),
                block.getBlockedId(),
                blocked.getFullName(),
                blocked.getProfilePictureId(),
                block.getCreatedAt()
        );
    }

    public record blockresponse(
            UUID id,
            UUID blockerId,
            UUID blockedId,
            String blockedName,
            UUID blockedProfilePictureId,
            Instant createdAt
    ) {}

    public record blocksummary(
            UUID userId,
            String fullName,
            String headline,
            UUID profilePictureId,
            String profileSlug,
            Instant createdAt
    ) {}

    public record blocklistresponse(
            List<blocksummary> blockedUsers,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}
}