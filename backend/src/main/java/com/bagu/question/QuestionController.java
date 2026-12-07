package com.bagu.question;

import com.bagu.common.ApiResponse;
import com.bagu.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class QuestionController {
    private final QuestionService questionService;

    public QuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    @GetMapping("/categories")
    public ApiResponse<List<QuestionDtos.CategoryStats>> categories(@AuthenticationPrincipal UserPrincipal user) {
        return ApiResponse.ok(questionService.listCategoriesWithStats(user.id()));
    }

    @GetMapping("/questions")
    public ApiResponse<QuestionDtos.QuestionListResponse> list(
            @AuthenticationPrincipal UserPrincipal user,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String masteryStatus,
            @RequestParam(required = false) String keyword
    ) {
        return ApiResponse.ok(questionService.listQuestions(user.id(), categoryId, masteryStatus, keyword));
    }

    @GetMapping("/questions/next")
    public ApiResponse<QuestionDtos.QuestionDetail> next(
            @AuthenticationPrincipal UserPrincipal user,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String masteryStatus,
            @RequestParam(defaultValue = "SEQUENTIAL") String mode,
            @RequestParam(required = false) Long currentQuestionId
    ) {
        return ApiResponse.ok(questionService.drawNext(user.id(), categoryId, masteryStatus, mode, currentQuestionId));
    }

    @GetMapping("/questions/{id}")
    public ApiResponse<QuestionDtos.QuestionDetail> detail(
            @AuthenticationPrincipal UserPrincipal user,
            @PathVariable Long id
    ) {
        return ApiResponse.ok(questionService.getQuestionDetail(user.id(), id));
    }

    @PutMapping("/questions/{id}/mastery")
    public ApiResponse<QuestionDtos.QuestionDetail> updateMastery(
            @AuthenticationPrincipal UserPrincipal user,
            @PathVariable Long id,
            @Valid @RequestBody QuestionDtos.MasteryUpdateRequest request
    ) {
        return ApiResponse.ok(questionService.updateMastery(user.id(), id, request.masteryStatus()));
    }
}
