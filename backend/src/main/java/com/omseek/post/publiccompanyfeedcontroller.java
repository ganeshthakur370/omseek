package com.omseek.post;

import com.omseek.common.apiresponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.UUID;

@RestController
public class publiccompanyfeedcontroller {
    private final postservice postService;
    public publiccompanyfeedcontroller(postservice postService) { this.postService = postService; }

    @GetMapping("/public/companies/{companyId}/posts")
    public ResponseEntity<apiresponse<postservice.postlistresponse>> getPublicCompanyPosts(
            @PathVariable UUID companyId,
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(postService.getPublicCompanyPosts(companyId, userId, page, Math.min(size, 50)));
    }
}
