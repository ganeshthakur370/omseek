package com.omseek.post;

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
public class postcontroller {

    private final postservice postService;

    public postcontroller(postservice postService) {
        this.postService = postService;
    }

    @GetMapping("/feed")
    public ResponseEntity<apiresponse<postservice.postlistresponse>> getFeed(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var response = postService.getFeed(userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/posts/{postId}")
    public ResponseEntity<apiresponse<postservice.postresponse>> getPost(
            @PathVariable UUID postId,
            @AuthenticationPrincipal UUID userId) {
        var response = postService.getPost(postId, userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @PostMapping("/posts")
    public ResponseEntity<apiresponse<postservice.postresponse>> createPost(
            @Valid @RequestBody postservice.postcreaterequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = postService.createPost(request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @PatchMapping("/posts/{postId}")
    public ResponseEntity<apiresponse<postservice.postresponse>> updatePost(
            @PathVariable UUID postId,
            @Valid @RequestBody postservice.postupdaterequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = postService.updatePost(postId, request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @DeleteMapping("/posts/{postId}")
    public ResponseEntity<apiresponse<Void>> deletePost(
            @PathVariable UUID postId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = postService.deletePost(postId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/posts/{postId}/like")
    public ResponseEntity<apiresponse<postservice.likeresponse>> likePost(
            @PathVariable UUID postId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = postService.likePost(postId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @DeleteMapping("/posts/{postId}/like")
    public ResponseEntity<apiresponse<postservice.likeresponse>> unlikePost(
            @PathVariable UUID postId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = postService.unlikePost(postId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/posts/{postId}/comments")
    public ResponseEntity<apiresponse<postservice.commentresponse>> addComment(
            @PathVariable UUID postId,
            @Valid @RequestBody postservice.commentrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = postService.addComment(postId, request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @PatchMapping("/comments/{commentId}")
    public ResponseEntity<apiresponse<postservice.commentresponse>> updateComment(
            @PathVariable UUID commentId,
            @Valid @RequestBody postservice.commentrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = postService.updateComment(commentId, request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @DeleteMapping("/comments/{commentId}")
    public ResponseEntity<apiresponse<Void>> deleteComment(
            @PathVariable UUID commentId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = postService.deleteComment(commentId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @GetMapping("/posts/{postId}/comments")
    public ResponseEntity<apiresponse<postservice.commentlistresponse>> getComments(
            @PathVariable UUID postId,
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        var response = postService.getComments(postId, userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }

    @PostMapping("/posts/{postId}/repost")
    public ResponseEntity<apiresponse<postservice.repostresponse>> repost(
            @PathVariable UUID postId,
            @RequestBody(required = false) postservice.repostrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = postService.repost(postId, request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @DeleteMapping("/posts/{postId}/repost")
    public ResponseEntity<apiresponse<postservice.repostresponse>> undoRepost(
            @PathVariable UUID postId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = postService.undoRepost(postId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/posts/{postId}/save")
    public ResponseEntity<apiresponse<postservice.saveresponse>> savePost(
            @PathVariable UUID postId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = postService.savePost(postId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @DeleteMapping("/posts/{postId}/save")
    public ResponseEntity<apiresponse<postservice.saveresponse>> unsavePost(
            @PathVariable UUID postId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = postService.unsavePost(postId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @GetMapping("/posts/saved")
    public ResponseEntity<apiresponse<postservice.postlistresponse>> getSavedPosts(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var response = postService.getSavedPosts(userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }

    @PostMapping("/posts/{postId}/report")
    public ResponseEntity<apiresponse<Void>> reportPost(
            @PathVariable UUID postId,
            @Valid @RequestBody postservice.postreportrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = postService.reportPost(postId, request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }
}