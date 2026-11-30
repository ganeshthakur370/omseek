package com.omseek.feed;

import com.omseek.common.apiresponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.UUID;

@RestController
@RequestMapping("/feed")
public class feedcontroller {

    private final feedservice feedService;

    public feedcontroller(feedservice feedService) {
        this.feedService = feedService;
    }

    @GetMapping
    public ResponseEntity<apiresponse<feedservice.feedlistresponse>> getFeed(@AuthenticationPrincipal UUID userId,
                                                              @RequestParam(defaultValue = "0") int page,
                                                              @RequestParam(defaultValue = "20") int size) {
        var response = feedService.getFeed(userId, page, size);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/public/feed")
    public ResponseEntity<apiresponse<feedservice.feedlistresponse>> getPublicFeed(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(feedService.getPublicFeed(userId, page, size));
    }

    @PostMapping
    public ResponseEntity<apiresponse<feedservice.postdto>> createPost(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody createpostdto request,
            HttpServletRequest httpRequest) {
        var response = feedService.createPost(userId, request, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @PostMapping("/{postId}/like")
    public ResponseEntity<apiresponse<Void>> likePost(@PathVariable UUID postId,
                                                       @AuthenticationPrincipal UUID userId,
                                                       HttpServletRequest httpRequest) {
        var response = feedService.likePost(postId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/{postId}/comment")
    public ResponseEntity<apiresponse<feedservice.commentdto>> commentOnPost(@PathVariable UUID postId,
                                                                              @AuthenticationPrincipal UUID userId,
                                                                              @Valid @RequestBody createcommentdto request,
                                                                              HttpServletRequest httpRequest) {
        var response = feedService.addComment(postId, userId, request, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    public record createpostdto(String content) { }
    public record createcommentdto(String content) { }
}
