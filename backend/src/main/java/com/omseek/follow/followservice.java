package com.omseek.follow;
import java.util.Map;
import java.time.Instant;

import com.omseek.auth.account;
import com.omseek.auth.accountrepository;
import com.omseek.company.company;
import com.omseek.company.companyrepository;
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
public class followservice {

    private final followrepository followRepository;
    private final accountrepository accountRepository;
    private final companyrepository companyRepository;
    private final notificationservice notificationService;
    private final auditservice auditService;

    public followservice(followrepository followRepository,
                         accountrepository accountRepository,
                         companyrepository companyRepository,
                         notificationservice notificationService,
                         auditservice auditService) {
        this.followRepository = followRepository;
        this.accountRepository = accountRepository;
        this.companyRepository = companyRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Transactional
    public apiresponse<followresponse> followUser(UUID followeeId, UUID userId, HttpServletRequest httpRequest) {
        if (followeeId.equals(userId)) {
            return apiresponse.error("Cannot follow yourself");
        }

        var followeeOpt = accountRepository.findById(followeeId);
        if (followeeOpt.isEmpty() || followeeOpt.get().isBlocked() || followeeOpt.get().isSuspended()) {
            return apiresponse.error("User not found");
        }

        if (followRepository.existsByFollowerIdAndFolloweeIdAndFolloweeType(userId, followeeId, "USER")) {
            return apiresponse.error("Already following this user");
        }

        var follow = new follow();
        follow.setFollowerId(userId);
        follow.setFolloweeId(followeeId);
        follow.setFolloweeType("USER");
        followRepository.save(follow);

        notificationService.createNotification(followeeId, "NEW_FOLLOWER",
                "New follower",
                accountRepository.findById(userId).map(account::getFullName).orElse("Someone") + " started following you.",
                follow.getId(), "follow");

        auditService.log(userId, "FOLLOW_USER", "follow", follow.getId(),
                null, Map.of("followeeId", followeeId), httpRequest);

        return apiresponse.ok(toFollowResponse(follow, followeeOpt.get()), "Now following");
    }

    @Transactional
    public apiresponse<Void> unfollowUser(UUID followeeId, UUID userId, HttpServletRequest httpRequest) {
        var followOpt = followRepository.findUserFollow(userId, followeeId);
        if (followOpt.isEmpty()) {
            return apiresponse.error("Not following this user");
        }

        followRepository.delete(followOpt.get());

        auditService.log(userId, "UNFOLLOW_USER", "follow", followOpt.get().getId(),
                Map.of("followeeId", followeeId), null, httpRequest);

        return apiresponse.ok(null, "Unfollowed");
    }

    @Transactional
    public apiresponse<followresponse> followCompany(UUID companyId, UUID userId, HttpServletRequest httpRequest) {
        var companyOpt = companyRepository.findById(companyId);
        if (companyOpt.isEmpty() || companyOpt.get().getDeletedAt() != null) {
            return apiresponse.error("Company not found");
        }

        if (!"VERIFIED".equals(companyOpt.get().getStatus())) {
            return apiresponse.error("Can only follow verified companies");
        }

        if (followRepository.existsByFollowerIdAndFolloweeIdAndFolloweeType(userId, companyId, "COMPANY")) {
            return apiresponse.error("Already following this company");
        }

        var follow = new follow();
        follow.setFollowerId(userId);
        follow.setFolloweeId(companyId);
        follow.setFolloweeType("COMPANY");
        follow.setCompanyId(companyId);
        followRepository.save(follow);

        auditService.log(userId, "FOLLOW_COMPANY", "follow", follow.getId(),
                null, Map.of("companyId", companyId), httpRequest);

        return apiresponse.ok(toCompanyFollowResponse(follow, companyOpt.get()), "Now following company");
    }

    @Transactional
    public apiresponse<Void> unfollowCompany(UUID companyId, UUID userId, HttpServletRequest httpRequest) {
        var followOpt = followRepository.findByFollowerIdAndFolloweeIdAndFolloweeType(userId, companyId, "COMPANY");
        if (followOpt.isEmpty()) {
            return apiresponse.error("Not following this company");
        }

        followRepository.delete(followOpt.get());

        auditService.log(userId, "UNFOLLOW_COMPANY", "follow", followOpt.get().getId(),
                Map.of("companyId", companyId), null, httpRequest);

        return apiresponse.ok(null, "Unfollowed company");
    }

    public apiresponse<followlistresponse> getFollowers(UUID userId, int page, int size) {
        var follows = followRepository.findByFolloweeIdAndFolloweeType(userId, "USER");
        var allResponses = follows.stream().map(this::toFollowerSummary).collect(Collectors.toList());
        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? 20 : Math.min(size, 50);
        int start = (int) Math.min((long) safePage * safeSize, allResponses.size());
        int end = Math.min(start + safeSize, allResponses.size());
        var responses = allResponses.subList(start, end);
        return apiresponse.ok(new followlistresponse(responses, safePage, safeSize, allResponses.size(), (int) Math.ceil(allResponses.size() / (double) safeSize)));
    }

    public apiresponse<followlistresponse> getFollowing(UUID userId, int page, int size) {
        var follows = followRepository.findByFollowerIdAndFolloweeType(userId, "USER");
        var allResponses = follows.stream().map(this::toFollowingSummary).collect(Collectors.toList());
        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? 20 : Math.min(size, 50);
        int start = (int) Math.min((long) safePage * safeSize, allResponses.size());
        int end = Math.min(start + safeSize, allResponses.size());
        var responses = allResponses.subList(start, end);
        return apiresponse.ok(new followlistresponse(responses, safePage, safeSize, allResponses.size(), (int) Math.ceil(allResponses.size() / (double) safeSize)));
    }

    public apiresponse<followlistresponse> getFollowedCompanies(UUID userId, int page, int size) {
        var follows = followRepository.findByFollowerIdAndFolloweeType(userId, "COMPANY");
        var allResponses = follows.stream().map(this::toCompanyFollowSummary).collect(Collectors.toList());
        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? 20 : Math.min(size, 50);
        int start = (int) Math.min((long) safePage * safeSize, allResponses.size());
        int end = Math.min(start + safeSize, allResponses.size());
        var responses = allResponses.subList(start, end);
        return apiresponse.ok(new followlistresponse(responses, safePage, safeSize, allResponses.size(), (int) Math.ceil(allResponses.size() / (double) safeSize)));
    }

    public apiresponse<followlistresponse> getCompanyFollowers(UUID companyId, int page, int size) {
        var follows = followRepository.findByFolloweeIdAndFolloweeType(companyId, "COMPANY");
        var allResponses = follows.stream().map(this::toCompanyFollowerSummary).collect(Collectors.toList());
        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? 20 : Math.min(size, 50);
        int start = (int) Math.min((long) safePage * safeSize, allResponses.size());
        int end = Math.min(start + safeSize, allResponses.size());
        var responses = allResponses.subList(start, end);
        return apiresponse.ok(new followlistresponse(responses, safePage, safeSize, allResponses.size(), (int) Math.ceil(allResponses.size() / (double) safeSize)));
    }

    private followresponse toFollowResponse(follow follow, account followee) {
        var followerOpt = accountRepository.findById(follow.getFollowerId());
        return new followresponse(
                follow.getId(),
                follow.getFollowerId(),
                followerOpt.map(account::getFullName).orElse(null),
                followerOpt.map(account::getProfilePictureId).orElse(null),
                follow.getFolloweeId(),
                followee.getFullName(),
                followee.getProfilePictureId(),
                follow.getFolloweeType(),
                follow.getCreatedAt()
        );
    }

    private followresponse toCompanyFollowResponse(follow follow, company company) {
        var followerOpt = accountRepository.findById(follow.getFollowerId());
        return new followresponse(
                follow.getId(),
                follow.getFollowerId(),
                followerOpt.map(account::getFullName).orElse(null),
                followerOpt.map(account::getProfilePictureId).orElse(null),
                follow.getFolloweeId(),
                company.getName(),
                company.getLogoId(),
                follow.getFolloweeType(),
                follow.getCreatedAt()
        );
    }

    private followersummary toFollowerSummary(follow follow) {
        var followerOpt = accountRepository.findById(follow.getFollowerId());
        return new followersummary(
                follow.getFollowerId(),
                followerOpt.map(account::getFullName).orElse(null),
                followerOpt.map(account::getHeadline).orElse(null),
                followerOpt.map(account::getProfilePictureId).orElse(null),
                followerOpt.map(account::getProfileSlug).orElse(null),
                follow.getCreatedAt()
        );
    }

    private followersummary toFollowingSummary(follow follow) {
        var followeeOpt = accountRepository.findById(follow.getFolloweeId());
        return new followersummary(
                follow.getFolloweeId(),
                followeeOpt.map(account::getFullName).orElse(null),
                followeeOpt.map(account::getHeadline).orElse(null),
                followeeOpt.map(account::getProfilePictureId).orElse(null),
                followeeOpt.map(account::getProfileSlug).orElse(null),
                follow.getCreatedAt()
        );
    }

    private companyfollowsummary toCompanyFollowSummary(follow follow) {
        var companyOpt = companyRepository.findById(follow.getFolloweeId());
        return new companyfollowsummary(
                follow.getFolloweeId(),
                companyOpt.map(company::getName).orElse(null),
                companyOpt.map(company::getIndustry).orElse(null),
                companyOpt.map(company::getLogoId).orElse(null),
                follow.getCreatedAt()
        );
    }

    private companyfollowsummary toCompanyFollowerSummary(follow follow) {
        var followerOpt = accountRepository.findById(follow.getFollowerId());
        return new companyfollowsummary(
                follow.getFollowerId(),
                followerOpt.map(account::getFullName).orElse(null),
                null,
                followerOpt.map(account::getProfilePictureId).orElse(null),
                follow.getCreatedAt()
        );
    }

    public record followresponse(
            UUID id,
            UUID followerId,
            String followerName,
            UUID followerProfilePictureId,
            UUID followeeId,
            String followeeName,
            UUID followeeProfilePictureId,
            String followeeType,
            Instant createdAt
    ) {}

    public record followersummary(
            UUID userId,
            String fullName,
            String headline,
            UUID profilePictureId,
            String profileSlug,
            Instant createdAt
    ) {}

    public record companyfollowsummary(
            UUID id,
            String name,
            String industry,
            UUID logoId,
            Instant createdAt
    ) {}

    public record followlistresponse(
            List<?> follows,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}
}
