package com.omseek.feed;

import com.omseek.common.apiresponse;
import com.omseek.post.postservice;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class feedservice {
    private final postservice postService;

    public feedservice(postservice postService) {
        this.postService = postService;
    }

    public apiresponse<feedlistresponse> getFeed(UUID userId, int page, int size) {
        var result = postService.getFeed(userId, page, Math.min(size, 50));
        if (!result.success() || result.data() == null) return apiresponse.error(result.message());
        var posts = result.data().posts().stream()
                .map(post -> new feedresponse(post.id(), post.authorId(), post.authorName(), post.authorProfileSlug(),
                        post.companyId(), post.companyName(), post.content(), post.postType(), post.visibility(),
                        post.latestReposterName(), post.latestRepostCommentary(), post.createdAt() == null ? null : post.createdAt().toString(),
                        (int) post.likeCount(), (int) post.commentCount(), (int) post.repostCount(),
                        post.liked(), post.reposted(), post.saved(), post.media()))
                .collect(Collectors.toList());
        return apiresponse.ok(new feedlistresponse(posts, result.data().page(), result.data().size(),
                result.data().totalElements(), result.data().totalPages()));
    }

    public apiresponse<feedlistresponse> getPublicFeed(UUID userId, int page, int size) {
        var result = postService.getPublicFeed(userId, page, Math.min(size, 50));
        if (!result.success() || result.data() == null) return apiresponse.error(result.message());
        var posts = result.data().posts().stream()
                .map(post -> new feedresponse(post.id(), post.authorId(), post.authorName(), post.authorProfileSlug(),
                        post.companyId(), post.companyName(), post.content(), post.postType(), post.visibility(),
                        post.latestReposterName(), post.latestRepostCommentary(), post.createdAt() == null ? null : post.createdAt().toString(),
                        (int) post.likeCount(), (int) post.commentCount(), (int) post.repostCount(),
                        post.liked(), post.reposted(), post.saved(), post.media()))
                .collect(Collectors.toList());
        return apiresponse.ok(new feedlistresponse(posts, result.data().page(), result.data().size(),
                result.data().totalElements(), result.data().totalPages()));
    }

    public apiresponse<postdto> createPost(UUID userId, feedcontroller.createpostdto request, HttpServletRequest httpRequest) {
        var createRequest = new postservice.postcreaterequest(request.content(), "GENERAL", "PUBLIC", null, List.of());
        var result = postService.createPost(createRequest, userId, httpRequest);
        if (!result.success() || result.data() == null) return apiresponse.error(result.message());
        var post = result.data();
        return apiresponse.ok(new postdto(post.id(), post.authorId(), post.content(),
                post.createdAt() == null ? null : post.createdAt().toString()), result.message());
    }

    public apiresponse<Void> likePost(UUID postId, UUID userId, HttpServletRequest request) {
        var result = postService.likePost(postId, userId, request);
        if (!result.success()) return apiresponse.error(result.message());
        return apiresponse.ok(null, "Post liked");
    }

    public apiresponse<commentdto> addComment(UUID postId, UUID userId, feedcontroller.createcommentdto request,
                                                HttpServletRequest httpRequest) {
        var result = postService.addComment(postId, new postservice.commentrequest(request.content(), null), userId, httpRequest);
        if (!result.success() || result.data() == null) return apiresponse.error(result.message());
        var comment = result.data();
        return apiresponse.ok(new commentdto(comment.id(), comment.authorId(), comment.authorName(),
                comment.content(), comment.createdAt() == null ? null : comment.createdAt().toString()), result.message());
    }

    public record feedresponse(UUID id, UUID authorId, String authorName, String authorProfileSlug,
                               UUID companyId, String companyName, String content, String postType, String visibility,
                               String latestReposterName, String latestRepostCommentary, String createdAt,
                               int likeCount, int commentCount, int repostCount,
                               boolean liked, boolean reposted, boolean saved,
                               List<postservice.mediaresponse> media) { }
    public record feedlistresponse(List<feedresponse> posts, int page, int size, long totalElements, int totalPages) { }
    public record postdto(UUID id, UUID authorId, String content, String createdAt) { }
    public record commentdto(UUID id, UUID authorId, String authorName, String content, String createdAt) { }
}
