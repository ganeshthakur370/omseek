package com.omseek.block;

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
public class blockcontroller {

    private final blockservice blockService;

    public blockcontroller(blockservice blockService) {
        this.blockService = blockService;
    }

    @PostMapping("/blocks/{blockedId}")
    public ResponseEntity<apiresponse<blockservice.blockresponse>> blockUser(
            @PathVariable UUID blockedId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = blockService.blockUser(blockedId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @DeleteMapping("/blocks/{blockedId}")
    public ResponseEntity<apiresponse<Void>> unblockUser(
            @PathVariable UUID blockedId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = blockService.unblockUser(blockedId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @GetMapping("/blocks")
    public ResponseEntity<apiresponse<blockservice.blocklistresponse>> getBlockedUsers(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var response = blockService.getBlockedUsers(userId, page, Math.min(size, 50));
        return ResponseEntity.ok(response);
    }
}