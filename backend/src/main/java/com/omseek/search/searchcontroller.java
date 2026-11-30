package com.omseek.search;

import com.omseek.common.apiresponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.UUID;

@RestController
@RequestMapping("/user")
public class searchcontroller {

    private final searchservice searchService;

    public searchcontroller(searchservice searchService) {
        this.searchService = searchService;
    }

    @GetMapping("/search")
    public ResponseEntity<apiresponse<searchservice.searchresponse>> search(
            @RequestParam String q,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String workMode,
            @RequestParam(required = false) String employmentType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UUID userId) {

        var request = new searchservice.searchrequest(q, type, location, workMode, employmentType, page, Math.min(size, 50));
        var response = searchService.search(request, userId);
        return ResponseEntity.ok(response);
    }
}