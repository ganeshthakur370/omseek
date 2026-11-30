package com.omseek.profile;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.omseek.common.apiresponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("")
public class profilecontroller {

    private final profileservice profileService;

    public profilecontroller(profileservice profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/user/profile")
    public ResponseEntity<apiresponse<profileservice.profileresponse>> getMyProfile(
            @AuthenticationPrincipal UUID userId) {
        var response = profileService.getProfile(userId, userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @GetMapping("/user/profile/{userId}")
    public ResponseEntity<apiresponse<profileservice.profileresponse>> getProfile(
            @PathVariable UUID userId,
            @AuthenticationPrincipal UUID viewerId) {
        var response = profileService.getProfile(userId, viewerId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @GetMapping("/public/profile/{slug}")
    public ResponseEntity<apiresponse<profileservice.profileresponse>> getPublicProfile(
            @PathVariable String slug) {
        var response = profileService.getPublicProfile(slug);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @PatchMapping("/user/profile")
    public ResponseEntity<apiresponse<profileservice.profileresponse>> updateProfile(
            @Valid @RequestBody profileservice.profilerequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = profileService.updateProfile(userId, request, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/user/profile/sections")
    public ResponseEntity<apiresponse<profileservice.profilesectionresponse>> addSection(
            @Valid @RequestBody profileservice.createsectionrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = profileService.addSection(userId, request, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @PatchMapping("/user/profile/sections/{sectionId}")
    public ResponseEntity<apiresponse<profileservice.profilesectionresponse>> updateSection(
            @PathVariable UUID sectionId,
            @Valid @RequestBody profileservice.updatesectionrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = profileService.updateSection(userId, sectionId, request, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @DeleteMapping("/user/profile/sections/{sectionId}")
    public ResponseEntity<apiresponse<Void>> deleteSection(
            @PathVariable UUID sectionId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = profileService.deleteSection(userId, sectionId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @PutMapping("/user/profile/sections/reorder")
    public ResponseEntity<apiresponse<Void>> reorderSections(
            @RequestBody List<UUID> sectionIds,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = profileService.reorderSections(userId, sectionIds, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }
}