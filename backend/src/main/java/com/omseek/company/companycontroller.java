package com.omseek.company;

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
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("")
public class companycontroller {

    private final companyservice companyService;

    public companycontroller(companyservice companyService) {
        this.companyService = companyService;
    }

    @PostMapping("/user/companies")
    public ResponseEntity<apiresponse<companyservice.companyresponse>> registerCompany(
            @Valid @RequestBody companyservice.companyregistrationrequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = companyService.registerCompany(request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @GetMapping("/user/companies/me")
    public ResponseEntity<apiresponse<companyservice.companyresponse>> getMyCompany(
            @AuthenticationPrincipal UUID userId) {
        var response = companyService.getMyCompany(userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @GetMapping("/user/companies/{companyId}")
    public ResponseEntity<apiresponse<companyservice.companyresponse>> getCompany(
            @PathVariable UUID companyId,
            @AuthenticationPrincipal UUID userId) {
        var response = companyService.getCompany(companyId, userId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @GetMapping("/public/companies/{companyId}")
    public ResponseEntity<apiresponse<companyservice.companyresponse>> getPublicCompany(
            @PathVariable UUID companyId) {
        var response = companyService.getPublicCompany(companyId);
        return ResponseEntity.status(response.success() ? 200 : 404).body(response);
    }

    @PatchMapping("/user/companies/{companyId}")
    public ResponseEntity<apiresponse<companyservice.companyresponse>> updateCompany(
            @PathVariable UUID companyId,
            @Valid @RequestBody companyservice.companyupdaterequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = companyService.updateCompany(companyId, request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @PostMapping("/user/companies/{companyId}/documents")
    public ResponseEntity<apiresponse<Void>> addDocument(
            @PathVariable UUID companyId,
            @RequestParam UUID fileId,
            @RequestParam String documentType,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = companyService.addDocument(companyId, fileId, documentType, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @GetMapping("/user/companies/{companyId}/documents")
    public ResponseEntity<apiresponse<List<companyverificationdocument>>> getDocuments(
            @PathVariable UUID companyId,
            @AuthenticationPrincipal UUID userId) {
        var response = companyService.getDocuments(companyId, userId);
        return ResponseEntity.status(response.success() ? 200 : 403).body(response);
    }

    @GetMapping("/user/companies/{companyId}/members")
    public ResponseEntity<apiresponse<List<companyservice.companymemberresponse>>> getMembers(
            @PathVariable UUID companyId,
            @AuthenticationPrincipal UUID userId) {
        var response = companyService.getMembers(companyId, userId);
        return ResponseEntity.status(response.success() ? 200 : 403).body(response);
    }

    @PostMapping("/user/companies/{companyId}/members")
    public ResponseEntity<apiresponse<companyservice.companymemberresponse>> inviteRecruiter(
            @PathVariable UUID companyId,
            @Valid @RequestBody companyservice.recruiterviterequest request,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = companyService.inviteRecruiter(companyId, request, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 201 : 400).body(response);
    }

    @PatchMapping("/user/companies/{companyId}/members/{memberId}/approve")
    public ResponseEntity<apiresponse<companyservice.companymemberresponse>> approveMember(
            @PathVariable UUID companyId,
            @PathVariable UUID memberId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = companyService.approveMember(companyId, memberId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @DeleteMapping("/user/companies/{companyId}/members/{memberId}")
    public ResponseEntity<apiresponse<Void>> removeMember(
            @PathVariable UUID companyId,
            @PathVariable UUID memberId,
            @AuthenticationPrincipal UUID userId,
            HttpServletRequest httpRequest) {
        var response = companyService.removeMember(companyId, memberId, userId, httpRequest);
        return ResponseEntity.status(response.success() ? 200 : 400).body(response);
    }

    @GetMapping("/public/companies/search")
    public ResponseEntity<apiresponse<List<companyservice.companyresponse>>> searchCompanies(
            @RequestParam(required = false) String q) {
        var response = companyService.searchCompanies(q);
        return ResponseEntity.ok(response);
    }


}