package com.omseek.account;

import com.omseek.common.apiresponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.UUID;

@RestController
@RequestMapping("/account")
public class accountcontroller {

    private final accountservice accountService;

    public accountcontroller(accountservice accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/me")
    public ResponseEntity<apiresponse<accountservice.accountdto>> getMyAccount(@AuthenticationPrincipal UUID userId) {
        var response = accountService.getAccount(userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @PutMapping("/me")
    public ResponseEntity<apiresponse<accountservice.accountdto>> updateAccount(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody updatedto request,
            HttpServletRequest httpRequest) {
        var response = accountService.updateAccount(userId, request, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @DeleteMapping("/me")
    public ResponseEntity<apiresponse<Void>> deleteAccount(
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = accountService.deleteAccount(userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    public record updatedto(
            String fullName,
            String headline,
            String about,
            String location,
            String phone,
            String website,
            String githubUrl,
            String portfolioUrl,
            String profileSlug
    ) {}
}
