package com.omseek.follow;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.omseek.common.apiresponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.UUID;

@RestController
@RequestMapping("/user")
public class followcontroller {

    private final followservice followService;

    public followcontroller(followservice followService) {
        this.followService = followService;
    }

    @PostMapping("/follow/users/{followeeId}")
    public ResponseEntity<apiresponse<followservice.followresponse>> followUser(
            @PathVariable UUID followeeId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = followService.followUser(followeeId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @DeleteMapping("/follow/users/{followeeId}")
    public ResponseEntity<apiresponse<Void>> unfollowUser(
            @PathVariable UUID followeeId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = followService.unfollowUser(followeeId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/follow/companies/{companyId}")
    public ResponseEntity<apiresponse<followservice.followresponse>> followCompany(
            @PathVariable UUID companyId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = followService.followCompany(companyId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @DeleteMapping("/follow/companies/{companyId}")
    public ResponseEntity<apiresponse<Void>> unfollowCompany(
            @PathVariable UUID companyId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = followService.unfollowCompany(companyId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @GetMapping("/follow/followers")
    public ResponseEntity<apiresponse<followservice.followlistresponse>> getFollowers(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var response = followService.getFollowers(userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/follow/following")
    public ResponseEntity<apiresponse<followservice.followlistresponse>> getFollowing(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var response = followService.getFollowing(userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/follow/companies")
    public ResponseEntity<apiresponse<followservice.followlistresponse>> getFollowedCompanies(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var response = followService.getFollowedCompanies(userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/companies/{companyId}/followers")
    public ResponseEntity<apiresponse<followservice.followlistresponse>> getCompanyFollowers(
            @PathVariable UUID companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var response = followService.getCompanyFollowers(companyId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }
}