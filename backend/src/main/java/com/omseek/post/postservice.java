package com.omseek.post;

import com.omseek.auth.account;
import com.omseek.auth.accountrepository;
import com.omseek.auth.userrolerepository;
import com.omseek.company.company;
import com.omseek.company.companyrepository;
import com.omseek.company.companymemberrepository;
import com.omseek.common.apiresponse;
import com.omseek.common.auditservice;
import com.omseek.connection.connectionrepository;
import com.omseek.follow.follow;
import com.omseek.follow.followrepository;
import com.omseek.block.blockrepository;
import com.omseek.media.mediafilerepository;
import com.omseek.media.mediaservice;
import com.omseek.notification.notificationservice;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class postservice {

    private final postrepository postRepository;
    private final postmediarepository mediaRepository;
    private final postlikerepository likeRepository;
    private final postcommentrepository commentRepository;
    private final postrepostrepository repostRepository;
    private final postsaverepository saveRepository;
    private final postreportrepository reportRepository;
    private final hashtagrepository hashtagRepository;
    private final posthashtagrepository postHashtagRepository;
    private final postmentionrepository mentionRepository;
    private final accountrepository accountRepository;
    private final userrolerepository userRoleRepository;
    private final companyrepository companyRepository;
    private final companymemberrepository memberRepository;
    private final connectionrepository connectionRepository;
    private final followrepository followRepository;
    private final blockrepository blockRepository;
    private final mediafilerepository mediaFileRepository;
    private final mediaservice mediaService;
    private final notificationservice notificationService;
    private final auditservice auditService;

    public postservice(postrepository postRepository,
                       postmediarepository mediaRepository,
                       postlikerepository likeRepository,
                       postcommentrepository commentRepository,
                       postrepostrepository repostRepository,
                       postsaverepository saveRepository,
                       postreportrepository reportRepository,
                       hashtagrepository hashtagRepository,
                       posthashtagrepository postHashtagRepository,
                       postmentionrepository mentionRepository,
                       accountrepository accountRepository,
                       userrolerepository userRoleRepository,
                       companyrepository companyRepository,
                       companymemberrepository memberRepository,
                       connectionrepository connectionRepository,
                       followrepository followRepository,
                       blockrepository blockRepository,
                       mediafilerepository mediaFileRepository,
                       mediaservice mediaService,
                       notificationservice notificationService,
                       auditservice auditService) {
        this.postRepository = postRepository;
        this.mediaRepository = mediaRepository;
        this.likeRepository = likeRepository;
        this.commentRepository = commentRepository;
        this.repostRepository = repostRepository;
        this.saveRepository = saveRepository;
        this.reportRepository = reportRepository;
        this.hashtagRepository = hashtagRepository;
        this.postHashtagRepository = postHashtagRepository;
        this.mentionRepository = mentionRepository;
        this.accountRepository = accountRepository;
        this.userRoleRepository = userRoleRepository;
        this.companyRepository = companyRepository;
        this.memberRepository = memberRepository;
        this.connectionRepository = connectionRepository;
        this.followRepository = followRepository;
        this.blockRepository = blockRepository;
        this.mediaFileRepository = mediaFileRepository;
        this.mediaService = mediaService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    public apiresponse<postlistresponse> getFeed(UUID userId, int page, int size) {
        var connectionIds = getConnectionIds(userId);
        var followUserIds = getFollowUserIds(userId);
        var followCompanyIds = getFollowCompanyIds(userId);

        var authorIds = new ArrayList<UUID>();
        authorIds.addAll(connectionIds);
        authorIds.addAll(followUserIds);

        if (authorIds.isEmpty()) {
            authorIds.add(userId);
        }

        var blockedIds = getBlockedUserIds(userId);
        authorIds.removeAll(blockedIds);

        Pageable pageable = PageRequest.of(page, Math.min(size, 50), Sort.by("createdAt").descending());
        var posts = postRepository.findFeedPosts(authorIds, pageable);

        var responses = posts.getContent().stream()
                .filter(p -> !blockedIds.contains(p.getAuthorId()))
                .map(p -> toPostResponse(p, userId))
                .collect(Collectors.toList());

        return apiresponse.ok(new postlistresponse(responses, posts.getNumber(), posts.getSize(), posts.getTotalElements(), posts.getTotalPages()));
    }

    public apiresponse<postlistresponse> getPublicFeed(UUID userId, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 50), Sort.by("createdAt").descending());
        var posts = postRepository.findPublicPosts(pageable);
        var blockedIds = userId == null ? List.<UUID>of() : getBlockedUserIds(userId);
        var responses = posts.getContent().stream()
                .filter(post -> !blockedIds.contains(post.getAuthorId()))
                .map(post -> toPostResponse(post, userId))
                .collect(Collectors.toList());
        return apiresponse.ok(new postlistresponse(responses, posts.getNumber(), posts.getSize(), posts.getTotalElements(), posts.getTotalPages()));
    }

    public apiresponse<postlistresponse> getPublicCompanyPosts(UUID companyId, UUID userId, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 50), Sort.by("createdAt").descending());
        var posts = postRepository.findPublicCompanyPosts(companyId, pageable);
        var blockedIds = userId == null ? List.<UUID>of() : getBlockedUserIds(userId);
        var responses = posts.getContent().stream()
                .filter(post -> !blockedIds.contains(post.getAuthorId()))
                .map(post -> toPostResponse(post, userId))
                .collect(Collectors.toList());
        return apiresponse.ok(new postlistresponse(responses, posts.getNumber(), posts.getSize(), posts.getTotalElements(), posts.getTotalPages()));
    }

    public apiresponse<postresponse> getPost(UUID postId, UUID userId) {
        var postOpt = postRepository.findByIdAndDeletedFalse(postId);
        if (postOpt.isEmpty()) {
            return apiresponse.error("Post not found");
        }

        var post = postOpt.get();
        if (!canViewPost(post, userId)) {
            return apiresponse.error("Post not found");
        }

        return apiresponse.ok(toPostResponse(post, userId));
    }

    @Transactional
    public apiresponse<postresponse> createPost(postcreaterequest request, UUID userId, HttpServletRequest httpRequest) {
        var accountOpt = accountRepository.findById(userId);
        if (accountOpt.isEmpty() || accountOpt.get().isBlocked() || accountOpt.get().isSuspended()) {
            return apiresponse.error("Cannot create post");
        }

        if (request.mediaIds() != null) {
            for (UUID mediaId : request.mediaIds()) {
                var uploadedFile = mediaFileRepository.findById(mediaId).orElse(null);
                if (uploadedFile == null || uploadedFile.getUploadedBy() == null
                        || !uploadedFile.getUploadedBy().equals(userId)
                        || !"PRIVATE".equals(uploadedFile.getFileCategory())) {
                    return apiresponse.error("One or more attached files are unavailable or not owned by you");
                }
            }
        }

        var post = new post();
        post.setAuthorId(userId);
        post.setContent(sanitizeContent(request.content()));
        post.setPostType(request.postType() != null ? request.postType() : "GENERAL");
        post.setVisibility(request.visibility() != null ? request.visibility() : "PUBLIC");

        if (request.companyId() != null) {
            var companyOpt = companyRepository.findById(request.companyId());
            if (companyOpt.isEmpty() || !"VERIFIED".equals(companyOpt.get().getStatus())) {
                return apiresponse.error("Invalid company");
            }

            var membership = memberRepository.findByCompanyIdAndUserId(request.companyId(), userId);
            if (membership.isEmpty() || !"ACTIVE".equals(membership.get().getStatus()) ||
                    !Set.of("ADMIN", "RECRUITER").contains(membership.get().getMemberRole())) {
                return apiresponse.error("Not authorized to post on behalf of this company");
            }

            post.setCompanyId(request.companyId());
        }

        postRepository.save(post);

        if (request.mediaIds() != null && !request.mediaIds().isEmpty()) {
            for (int i = 0; i < request.mediaIds().size(); i++) {
                var mediaId = request.mediaIds().get(i);
                var mediaFileOpt = mediaFileRepository.findById(mediaId);
                if (mediaFileOpt.isPresent()) {
                    var storedMediaFile = mediaFileOpt.get();
                    storedMediaFile.setRelatedEntityType("POST");
                    storedMediaFile.setRelatedEntityId(post.getId());
                    mediaFileRepository.save(storedMediaFile);
                    var postMedia = new postmedia();
                    postMedia.setPostId(post.getId());
                    postMedia.setFileId(mediaId);
                    postMedia.setMediaType(determineMediaType(mediaFileOpt.get().getMimeType()));
                    postMedia.setDisplayOrder(i);
                    mediaRepository.save(postMedia);
                }
            }
        }

        processHashtags(post.getId(), post.getContent(), userId);
        processMentions(post.getId(), post.getContent(), userId);

        auditService.log(userId, "CREATE_POST", "post", post.getId(),
                null, Map.of("postType", post.getPostType(), "visibility", post.getVisibility()), httpRequest);

        notificationService.createNotification(userId, "POST_CREATED",
                "Post created",
                "Your post has been published.",
                post.getId(), "post");

        return apiresponse.ok(toPostResponse(post, userId), "Post created");
    }

    @Transactional
    public apiresponse<postresponse> updatePost(UUID postId, postupdaterequest request, UUID userId, HttpServletRequest httpRequest) {
        var postOpt = postRepository.findByIdAndDeletedFalse(postId);
        if (postOpt.isEmpty()) {
            return apiresponse.error("Post not found");
        }

        var post = postOpt.get();
        if (!post.getAuthorId().equals(userId)) {
            return apiresponse.error("Only the author can edit this post");
        }

        var oldContent = post.getContent();
        post.setContent(sanitizeContent(request.content()));
        post.setEdited(true);
        postRepository.save(post);

        postHashtagRepository.deleteByPostId(postId);
        mentionRepository.deleteByPostId(postId);
        processHashtags(post.getId(), post.getContent(), userId);
        processMentions(post.getId(), post.getContent(), userId);

        auditService.log(userId, "UPDATE_POST", "post", postId,
                Map.of("content", oldContent), Map.of("content", post.getContent()), httpRequest);

        return apiresponse.ok(toPostResponse(post, userId), "Post updated");
    }

    @Transactional
    public apiresponse<Void> deletePost(UUID postId, UUID userId, HttpServletRequest httpRequest) {
        var postOpt = postRepository.findByIdAndDeletedFalse(postId);
        if (postOpt.isEmpty()) {
            return apiresponse.error("Post not found");
        }

        var post = postOpt.get();
        if (!post.getAuthorId().equals(userId) && !userRoleRepository.existsByUserIdAndRole(userId, "ADMIN")) {
            return apiresponse.error("Not authorized to delete this post");
        }

        for (var attachedMedia : mediaRepository.findByPostIdOrderByDisplayOrderAsc(postId)) {
            var storedFile = mediaFileRepository.findById(attachedMedia.getFileId()).orElse(null);
            if (storedFile != null) mediaService.deleteFile(storedFile.getId(), storedFile.getUploadedBy(), httpRequest);
            mediaRepository.delete(attachedMedia);
        }
        post.setDeleted(true);
        post.setDeletedAt(Instant.now());
        postRepository.save(post);

        auditService.log(userId, "DELETE_POST", "post", postId,
                Map.of("deleted", false), Map.of("deleted", true), httpRequest);

        return apiresponse.ok(null, "Post deleted");
    }

    @Transactional
    public apiresponse<likeresponse> likePost(UUID postId, UUID userId, HttpServletRequest httpRequest) {
        var postOpt = postRepository.findByIdAndDeletedFalse(postId);
        if (postOpt.isEmpty()) {
            return apiresponse.error("Post not found");
        }

        var post = postOpt.get();
        if (!canViewPost(post, userId)) {
            return apiresponse.error("Post not found");
        }

        if (likeRepository.existsByPostIdAndUserId(postId, userId)) {
            return apiresponse.error("Already liked");
        }

        var like = new postlike();
        like.setPostId(postId);
        like.setUserId(userId);
        likeRepository.save(like);

        if (!post.getAuthorId().equals(userId)) {
            notificationService.createNotification(post.getAuthorId(), "POST_LIKE",
                    "New like on your post",
                    accountRepository.findById(userId).map(account::getFullName).orElse("Someone") + " liked your post.",
                    postId, "post");
        }

        auditService.log(userId, "LIKE_POST", "post", postId, null, null, httpRequest);

        return apiresponse.ok(new likeresponse(likeRepository.countByPostId(postId), true));
    }

    @Transactional
    public apiresponse<likeresponse> unlikePost(UUID postId, UUID userId, HttpServletRequest httpRequest) {
        var likeOpt = likeRepository.findByPostIdAndUserId(postId, userId);
        if (likeOpt.isEmpty()) {
            return apiresponse.error("Not liked");
        }

        likeRepository.delete(likeOpt.get());

        return apiresponse.ok(new likeresponse(likeRepository.countByPostId(postId), false));
    }

    @Transactional
    public apiresponse<commentresponse> addComment(UUID postId, commentrequest request, UUID userId, HttpServletRequest httpRequest) {
        var postOpt = postRepository.findByIdAndDeletedFalse(postId);
        if (postOpt.isEmpty()) {
            return apiresponse.error("Post not found");
        }

        var post = postOpt.get();
        if (!canViewPost(post, userId)) {
            return apiresponse.error("Post not found");
        }

        var comment = new postcomment();
        comment.setPostId(postId);
        comment.setUserId(userId);
        comment.setContent(sanitizeContent(request.content()));
        if (request.parentCommentId() != null) {
            var parentOpt = commentRepository.findById(request.parentCommentId());
            if (parentOpt.isPresent() && parentOpt.get().getPostId().equals(postId)) {
                comment.setParentCommentId(request.parentCommentId());
            }
        }
        commentRepository.save(comment);

        if (!post.getAuthorId().equals(userId)) {
            notificationService.createNotification(post.getAuthorId(), "POST_COMMENT",
                    "New comment on your post",
                    accountRepository.findById(userId).map(account::getFullName).orElse("Someone") + " commented on your post.",
                    postId, "post");
        }

        auditService.log(userId, "ADD_COMMENT", "post_comment", comment.getId(),
                null, Map.of("postId", postId), httpRequest);

        return apiresponse.ok(toCommentResponse(comment, userId));
    }

    @Transactional
    public apiresponse<commentresponse> updateComment(UUID commentId, commentrequest request, UUID userId, HttpServletRequest httpRequest) {
        var commentOpt = commentRepository.findById(commentId);
        if (commentOpt.isEmpty() || commentOpt.get().isDeleted()) {
            return apiresponse.error("Comment not found");
        }

        var comment = commentOpt.get();
        if (!comment.getUserId().equals(userId)) {
            return apiresponse.error("Only the author can edit this comment");
        }

        comment.setContent(sanitizeContent(request.content()));
        comment.setEdited(true);
        commentRepository.save(comment);

        return apiresponse.ok(toCommentResponse(comment, userId));
    }

    @Transactional
    public apiresponse<Void> deleteComment(UUID commentId, UUID userId, HttpServletRequest httpRequest) {
        var commentOpt = commentRepository.findById(commentId);
        if (commentOpt.isEmpty()) {
            return apiresponse.error("Comment not found");
        }

        var comment = commentOpt.get();
        if (!comment.getUserId().equals(userId) && !userRoleRepository.existsByUserIdAndRole(userId, "ADMIN")) {
            return apiresponse.error("Not authorized");
        }

        comment.setDeleted(true);
        commentRepository.save(comment);

        return apiresponse.ok(null, "Comment deleted");
    }

    public apiresponse<commentlistresponse> getComments(UUID postId, UUID userId, int page, int size) {
        var postOpt = postRepository.findByIdAndDeletedFalse(postId);
        if (postOpt.isEmpty()) {
            return apiresponse.error("Post not found");
        }

        var post = postOpt.get();
        if (!canViewPost(post, userId)) {
            return apiresponse.error("Post not found");
        }

        Pageable pageable = PageRequest.of(page, Math.min(size, 50), Sort.by("createdAt").ascending());
        var comments = commentRepository.findByPostIdAndParentCommentIdIsNullAndDeletedFalse(postId, pageable);

        var responses = comments.getContent().stream()
                .map(c -> toCommentResponse(c, userId))
                .collect(Collectors.toList());

        return apiresponse.ok(new commentlistresponse(responses, comments.getNumber(), comments.getSize(), comments.getTotalElements(), comments.getTotalPages()));
    }

    @Transactional
    public apiresponse<repostresponse> repost(UUID postId, repostrequest request, UUID userId, HttpServletRequest httpRequest) {
        var postOpt = postRepository.findByIdAndDeletedFalse(postId);
        if (postOpt.isEmpty()) {
            return apiresponse.error("Post not found");
        }

        var post = postOpt.get();
        if (!canViewPost(post, userId)) {
            return apiresponse.error("Post not found");
        }

        if (repostRepository.existsByPostIdAndUserId(postId, userId)) {
            return apiresponse.error("Already reposted");
        }

        var repost = new postrepost();
        repost.setPostId(postId);
        repost.setUserId(userId);
        repost.setCommentary(request == null ? null : sanitizeContent(request.commentary()));
        repostRepository.save(repost);

        auditService.log(userId, "REPOST", "post", postId, null, null, httpRequest);

        return apiresponse.ok(new repostresponse(repostRepository.countByPostId(postId), true, repost.getCommentary()));
    }

    @Transactional
    public apiresponse<repostresponse> undoRepost(UUID postId, UUID userId, HttpServletRequest httpRequest) {
        var repostOpt = repostRepository.findByPostIdAndUserId(postId, userId);
        if (repostOpt.isEmpty()) {
            return apiresponse.error("Not reposted");
        }

        repostRepository.delete(repostOpt.get());

        return apiresponse.ok(new repostresponse(repostRepository.countByPostId(postId), false, null));
    }

    @Transactional
    public apiresponse<saveresponse> savePost(UUID postId, UUID userId, HttpServletRequest httpRequest) {
        var postOpt = postRepository.findByIdAndDeletedFalse(postId);
        if (postOpt.isEmpty()) {
            return apiresponse.error("Post not found");
        }

        var post = postOpt.get();
        if (!canViewPost(post, userId)) {
            return apiresponse.error("Post not found");
        }

        if (saveRepository.existsByPostIdAndUserId(postId, userId)) {
            return apiresponse.error("Already saved");
        }

        var save = new postsave();
        save.setPostId(postId);
        save.setUserId(userId);
        saveRepository.save(save);

        return apiresponse.ok(new saveresponse(saveRepository.countByPostId(postId), true));
    }

    @Transactional
    public apiresponse<saveresponse> unsavePost(UUID postId, UUID userId, HttpServletRequest httpRequest) {
        var saveOpt = saveRepository.findByPostIdAndUserId(postId, userId);
        if (saveOpt.isEmpty()) {
            return apiresponse.error("Not saved");
        }

        saveRepository.delete(saveOpt.get());

        return apiresponse.ok(new saveresponse(saveRepository.countByPostId(postId), false));
    }

    public apiresponse<postlistresponse> getSavedPosts(UUID userId, int page, int size) {
        var saved = saveRepository.findByUserId(userId);
        var postIds = saved.stream().map(postsave::getPostId).collect(Collectors.toList());

        if (postIds.isEmpty()) {
            return apiresponse.ok(new postlistresponse(List.of(), page, size, 0, 0));
        }

        Pageable pageable = PageRequest.of(page, Math.min(size, 50), Sort.by("createdAt").descending());
        var posts = postRepository.findAllById(postIds);

        var responses = posts.stream()
                .filter(p -> !p.isDeleted())
                .map(p -> toPostResponse(p, userId))
                .collect(Collectors.toList());

        return apiresponse.ok(new postlistresponse(responses, page, size, responses.size(), 1));
    }

    @Transactional
    public apiresponse<Void> reportPost(UUID postId, postreportrequest request, UUID userId, HttpServletRequest httpRequest) {
        var postOpt = postRepository.findByIdAndDeletedFalse(postId);
        if (postOpt.isEmpty()) {
            return apiresponse.error("Post not found");
        }

        var report = new postreport();
        report.setPostId(postId);
        report.setReportedBy(userId);
        report.setReason(request.reason());
        report.setDetails(request.details());
        reportRepository.save(report);

        auditService.log(userId, "REPORT_POST", "post", postId,
                null, Map.of("reason", request.reason()), httpRequest);

        return apiresponse.ok(null, "Post reported");
    }

    private boolean canViewPost(post post, UUID userId) {
        if ("PUBLIC".equals(post.getVisibility())) return true;
        if (post.getAuthorId().equals(userId)) return true;

        if ("CONNECTIONS".equals(post.getVisibility())) {
            var connection = connectionRepository.findByRequesterIdAndAddresseeIdAndStatus(userId, post.getAuthorId(), "ACCEPTED");
            if (connection.isEmpty()) {
                connection = connectionRepository.findByRequesterIdAndAddresseeIdAndStatus(post.getAuthorId(), userId, "ACCEPTED");
            }
            return connection.isPresent();
        }

        if ("FOLLOWERS".equals(post.getVisibility())) {
            return followRepository.existsByFollowerIdAndFolloweeIdAndFolloweeType(userId, post.getAuthorId(), "USER");
        }

        return false;
    }

    private List<UUID> getConnectionIds(UUID userId) {
        var connections = connectionRepository.findByRequesterIdOrAddresseeIdAndStatus(userId, "ACCEPTED");
        return connections.stream()
                .map(c -> c.getRequesterId().equals(userId) ? c.getAddresseeId() : c.getRequesterId())
                .collect(Collectors.toList());
    }

    private List<UUID> getFollowUserIds(UUID userId) {
        return followRepository.findByFollowerIdAndFolloweeType(userId, "USER").stream()
                .map(follow::getFolloweeId)
                .collect(Collectors.toList());
    }

    private List<UUID> getFollowCompanyIds(UUID userId) {
        return followRepository.findByFollowerIdAndFolloweeType(userId, "COMPANY").stream()
                .map(follow::getFolloweeId)
                .collect(Collectors.toList());
    }

    private List<UUID> getBlockedUserIds(UUID userId) {
        var blocks = blockRepository.findByBlockerId(userId);
        blocks.addAll(blockRepository.findByBlockedId(userId));
        return blocks.stream()
                .map(b -> b.getBlockerId().equals(userId) ? b.getBlockedId() : b.getBlockerId())
                .collect(Collectors.toList());
    }

    private String sanitizeContent(String content) {
        if (content == null) return "";
        return content.replaceAll("<[^>]*>", "").trim();
    }

    private void processHashtags(UUID postId, String content, UUID userId) {
        var pattern = Pattern.compile("#(\\w+)");
        var matcher = pattern.matcher(content);
        var tags = new HashSet<String>();
        while (matcher.find()) {
            tags.add(matcher.group(1).toLowerCase());
        }

        for (String tag : tags) {
            var hashtag = hashtagRepository.findByTag(tag).orElseGet(() -> {
                var h = new hashtag();
                h.setTag(tag);
                return hashtagRepository.save(h);
            });
            hashtag.setUsageCount(hashtag.getUsageCount() + 1);
            hashtagRepository.save(hashtag);

            var postHashtag = new posthashtag();
            postHashtag.setPostId(postId);
            postHashtag.setHashtagId(hashtag.getId());
            postHashtagRepository.save(postHashtag);
        }
    }

    private void processMentions(UUID postId, String content, UUID userId) {
        var pattern = Pattern.compile("@(\\w+)");
        var matcher = pattern.matcher(content);
        while (matcher.find()) {
            var username = matcher.group(1);
            var accountOpt = accountRepository.findByProfileSlug(username);
            if (accountOpt.isPresent()) {
                var mention = new postmention();
                mention.setPostId(postId);
                mention.setMentionedUserId(accountOpt.get().getId());
                mentionRepository.save(mention);

                if (!accountOpt.get().getId().equals(userId)) {
                    notificationService.createNotification(accountOpt.get().getId(), "POST_MENTION",
                            "You were mentioned in a post",
                            accountRepository.findById(userId).map(account::getFullName).orElse("Someone") + " mentioned you in a post.",
                            postId, "post");
                }
            }
        }
    }

    private String determineMediaType(String mimeType) {
        if (mimeType.startsWith("image/")) return "IMAGE";
        if (mimeType.startsWith("video/")) return "VIDEO";
        if ("application/pdf".equals(mimeType)) return "PDF";
        return "DOCUMENT";
    }

    private postresponse toPostResponse(post post, UUID currentUserId) {
        var authorOpt = accountRepository.findById(post.getAuthorId());
        var media = mediaRepository.findByPostIdOrderByDisplayOrderAsc(post.getId());
        var mediaResponses = media.stream()
                .map(m -> {
                    var fileOpt = mediaFileRepository.findById(m.getFileId());
                    return fileOpt.map(file -> {
                        var access = mediaService.getFile(file.getId(), currentUserId, null);
                        String fileUrl = access.success() && access.data() != null ? access.data().url() : null;
                        String thumbUrl = access.success() && access.data() != null ? access.data().thumbUrl() : null;
                        return new mediaresponse(file.getId(), file.getMimeType(), file.getFilePath(),
                                file.getThumbPath(), file.getWidth(), file.getHeight(), m.getMediaType(), fileUrl, thumbUrl);
                    }).orElse(null);
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        var companyName = post.getCompanyId() != null
                ? companyRepository.findById(post.getCompanyId()).map(company::getName).orElse(null)
                : null;

        boolean liked = currentUserId != null && likeRepository.existsByPostIdAndUserId(post.getId(), currentUserId);
        boolean reposted = currentUserId != null && repostRepository.existsByPostIdAndUserId(post.getId(), currentUserId);
        boolean saved = currentUserId != null && saveRepository.existsByPostIdAndUserId(post.getId(), currentUserId);
        var latestRepost = repostRepository.findTopByPostIdOrderByCreatedAtDesc(post.getId()).orElse(null);
        String latestReposterName = latestRepost == null ? null : accountRepository.findById(latestRepost.getUserId()).map(account::getFullName).orElse("A member");

        return new postresponse(
                post.getId(),
                post.getAuthorId(),
                authorOpt.map(account::getFullName).orElse(null),
                authorOpt.map(account::getProfilePictureId).orElse(null),
                authorOpt.map(account::getProfileSlug).orElse(null),
                post.getCompanyId(),
                companyName,
                post.getContent(),
                post.getPostType(),
                post.getVisibility(),
                post.isEdited(),
                latestReposterName,
                latestRepost == null ? null : latestRepost.getCommentary(),
                mediaResponses,
                likeRepository.countByPostId(post.getId()),
                commentRepository.countByPostIdAndDeletedFalse(post.getId()),
                repostRepository.countByPostId(post.getId()),
                saveRepository.countByPostId(post.getId()),
                liked,
                reposted,
                saved,
                post.getCreatedAt(),
                post.getUpdatedAt()
        );
    }

    private commentresponse toCommentResponse(postcomment comment, UUID currentUserId) {
        var authorOpt = accountRepository.findById(comment.getUserId());
        boolean liked = false;                                 
        return new commentresponse(
                comment.getId(),
                comment.getPostId(),
                comment.getUserId(),
                authorOpt.map(account::getFullName).orElse(null),
                authorOpt.map(account::getProfilePictureId).orElse(null),
                authorOpt.map(account::getProfileSlug).orElse(null),
                comment.getParentCommentId(),
                comment.getContent(),
                comment.isEdited(),
                liked,
                comment.getCreatedAt(),
                comment.getUpdatedAt()
        );
    }

    public record postcreaterequest(
            String content,
            String postType,
            String visibility,
            UUID companyId,
            List<UUID> mediaIds
    ) {}

    public record postupdaterequest(
            String content
    ) {}

    public record commentrequest(
            String content,
            UUID parentCommentId
    ) {}

    public record postreportrequest(
            String reason,
            String details
    ) {}

    public record postresponse(
            UUID id,
            UUID authorId,
            String authorName,
            UUID authorProfilePictureId,
            String authorProfileSlug,
            UUID companyId,
            String companyName,
            String content,
            String postType,
            String visibility,
            boolean edited,
            String latestReposterName,
            String latestRepostCommentary,
            List<mediaresponse> media,
            long likeCount,
            long commentCount,
            long repostCount,
            long saveCount,
            boolean liked,
            boolean reposted,
            boolean saved,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record mediaresponse(
            UUID id,
            String mimeType,
            String filePath,
            String thumbPath,
            Integer width,
            Integer height,
            String mediaType,
            String url,
            String thumbUrl
    ) {}

    public record likeresponse(
            long count,
            boolean liked
    ) {}

    public record repostrequest(String commentary) {}

    public record repostresponse(
            long count,
            boolean reposted,
            String commentary
    ) {}

    public record saveresponse(
            long count,
            boolean saved
    ) {}

    public record commentresponse(
            UUID id,
            UUID postId,
            UUID authorId,
            String authorName,
            UUID authorProfilePictureId,
            String authorProfileSlug,
            UUID parentCommentId,
            String content,
            boolean edited,
            boolean liked,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record commentlistresponse(
            List<commentresponse> comments,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record postlistresponse(
            List<postresponse> posts,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}
}