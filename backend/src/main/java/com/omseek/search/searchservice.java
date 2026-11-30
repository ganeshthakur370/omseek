package com.omseek.search;
import java.util.Set;

import com.omseek.auth.accountrepository;
import com.omseek.company.companyrepository;
import com.omseek.job.jobrepository;
import com.omseek.post.post;
import com.omseek.post.postrepository;
import com.omseek.block.blockrepository;
import com.omseek.common.apiresponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class searchservice {

    private final accountrepository accountRepository;
    private final companyrepository companyRepository;
    private final jobrepository jobRepository;
    private final postrepository postRepository;
    private final blockrepository blockRepository;

    public searchservice(accountrepository accountRepository,
                         companyrepository companyRepository,
                         jobrepository jobRepository,
                         postrepository postRepository,
                         blockrepository blockRepository) {
        this.accountRepository = accountRepository;
        this.companyRepository = companyRepository;
        this.jobRepository = jobRepository;
        this.postRepository = postRepository;
        this.blockRepository = blockRepository;
    }

    public apiresponse<searchresponse> search(searchrequest request, UUID userId) {
        int page = Math.max(0, request.page());
        int size = request.size() <= 0 ? 20 : Math.min(request.size(), 50);
        Pageable pageable = PageRequest.of(page, size);

        var blockedIds = getBlockedUserIds(userId);

        List<userresult> users = List.of();
        List<companyresult> companies = List.of();
        List<jobresult> jobs = List.of();
        List<postresult> posts = List.of();
        List<hashtagresult> hashtags = List.of();

        if (request.type() == null || "PEOPLE".equals(request.type()) || "ALL".equals(request.type())) {
            users = searchUsers(request.query(), pageable, blockedIds);
        }

        if (request.type() == null || "COMPANIES".equals(request.type()) || "ALL".equals(request.type())) {
            companies = searchCompanies(request.query(), pageable);
        }

        if (request.type() == null || "JOBS".equals(request.type()) || "ALL".equals(request.type())) {
            jobs = searchJobs(request.query(), request, pageable);
        }

        if (request.type() == null || "POSTS".equals(request.type()) || "ALL".equals(request.type())) {
            posts = searchPosts(request.query(), pageable, blockedIds, userId);
        }

        if (request.type() == null || "HASHTAGS".equals(request.type()) || "ALL".equals(request.type())) {
            hashtags = searchHashtags(request.query());
        }

        return apiresponse.ok(new searchresponse(users, companies, jobs, posts, hashtags));
    }

    private List<userresult> searchUsers(String query, Pageable pageable, Set<UUID> blockedIds) {
        if (query == null || query.isBlank()) return List.of();

        var results = accountRepository.searchUsers(query, pageable);
        return results.getContent().stream()
                .filter(u -> !blockedIds.contains(u.getId()))
                .map(u -> new userresult(
                        u.getId(),
                        u.getFullName(),
                        u.getHeadline(),
                        u.getProfilePictureId(),
                        u.getProfileSlug(),
                        u.getLocation()
                ))
                .collect(Collectors.toList());
    }

    private List<companyresult> searchCompanies(String query, Pageable pageable) {
        if (query == null || query.isBlank()) return List.of();

        var results = companyRepository.searchCompanies(query, pageable);
        return results.getContent().stream()
                .filter(c -> "VERIFIED".equals(c.getStatus()))
                .map(c -> new companyresult(
                        c.getId(),
                        c.getName(),
                        c.getIndustry(),
                        c.getLogoId(),
                        c.getHeadquarters(),
                        c.getSize()
                ))
                .collect(Collectors.toList());
    }

    private List<jobresult> searchJobs(String query, searchrequest request, Pageable pageable) {
        if (query == null || query.isBlank()) return List.of();

        var results = jobRepository.searchJobs(query, pageable);
        return results.getContent().stream()
                .filter(j -> {
                    if (request.location() != null && !request.location().isBlank()) {
                        return j.getLocation() != null && j.getLocation().toLowerCase().contains(request.location().toLowerCase());
                    }
                    if (request.workMode() != null && !request.workMode().isBlank()) {
                        return request.workMode().equals(j.getWorkMode());
                    }
                    if (request.employmentType() != null && !request.employmentType().isBlank()) {
                        return request.employmentType().equals(j.getEmploymentType());
                    }
                    return true;
                })
                .map(j -> new jobresult(
                        j.getId(),
                        j.getTitle(),
                        j.getLocation(),
                        j.getSalaryMin(),
                        j.getSalaryMax(),
                        j.getCurrency(),
                        j.getEmploymentType(),
                        j.getWorkMode(),
                        j.getCompanyId()
                ))
                .collect(Collectors.toList());
    }

    private List<postresult> searchPosts(String query, Pageable pageable, Set<UUID> blockedIds, UUID userId) {
        if (query == null || query.isBlank()) return List.of();

        var results = postRepository.searchPosts(query, pageable);
        return results.getContent().stream()
                .filter(p -> !blockedIds.contains(p.getAuthorId()))
                .filter(p -> canViewPost(p, userId))
                .map(p -> new postresult(
                        p.getId(),
                        p.getAuthorId(),
                        p.getContent(),
                        p.getPostType(),
                        p.getCreatedAt()
                ))
                .collect(Collectors.toList());
    }

    private List<hashtagresult> searchHashtags(String query) {
        if (query == null || query.isBlank()) return List.of();

        var tags = postRepository.findHashtags(query);
        return tags.stream()
                .map(t -> new hashtagresult(t.getId(), t.getTag(), t.getUsageCount()))
                .collect(Collectors.toList());
    }

    private boolean canViewPost(post post, UUID userId) {
        if ("PUBLIC".equals(post.getVisibility())) return true;
        if (post.getAuthorId().equals(userId)) return true;
        return false;
    }

    private Set<UUID> getBlockedUserIds(UUID userId) {
        if (userId == null) return Set.of();
        var blocks = blockRepository.findByBlockerId(userId);
        blocks.addAll(blockRepository.findByBlockedId(userId));
        return blocks.stream()
                .map(b -> b.getBlockerId().equals(userId) ? b.getBlockedId() : b.getBlockerId())
                .collect(Collectors.toSet());
    }

    public record searchrequest(
            String query,
            String type,
            String location,
            String workMode,
            String employmentType,
            int page,
            int size
    ) {}

    public record searchresponse(
            List<userresult> users,
            List<companyresult> companies,
            List<jobresult> jobs,
            List<postresult> posts,
            List<hashtagresult> hashtags
    ) {}

    public record userresult(
            UUID id,
            String fullName,
            String headline,
            UUID profilePictureId,
            String profileSlug,
            String location
    ) {}

    public record companyresult(
            UUID id,
            String name,
            String industry,
            UUID logoId,
            String headquarters,
            String size
    ) {}

    public record jobresult(
            UUID id,
            String title,
            String location,
            Long salaryMin,
            Long salaryMax,
            String currency,
            String employmentType,
            String workMode,
            UUID companyId
    ) {}

    public record postresult(
            UUID id,
            UUID authorId,
            String content,
            String postType,
            java.time.Instant createdAt
    ) {}

    public record hashtagresult(
            UUID id,
            String tag,
            int usageCount
    ) {}
}
