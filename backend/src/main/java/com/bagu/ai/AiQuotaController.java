package com.bagu.ai;

import com.bagu.common.ApiResponse;
import com.bagu.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class AiQuotaController {
    private final AiRateLimiter rateLimiter;

    public AiQuotaController(AiRateLimiter rateLimiter) {
        this.rateLimiter = rateLimiter;
    }

    @GetMapping("/quota")
    public ApiResponse<AiRateLimiter.QuotaStatus> quota(@AuthenticationPrincipal UserPrincipal user) {
        return ApiResponse.ok(rateLimiter.getQuotaStatus(user.id()));
    }
}
