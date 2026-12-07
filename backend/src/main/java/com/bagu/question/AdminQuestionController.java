package com.bagu.question;

import com.bagu.category.CategoryEntity;
import com.bagu.common.ApiResponse;
import com.bagu.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminQuestionController {
    private final QuestionService questionService;

    public AdminQuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    @GetMapping("/categories")
    public ApiResponse<List<QuestionDtos.CategoryStats>> listCategories(@AuthenticationPrincipal UserPrincipal admin) {
        return ApiResponse.ok(questionService.listCategoriesWithStats(admin.id()));
    }

    @PostMapping("/categories")
    public ApiResponse<CategoryEntity> createCategory(@Valid @RequestBody QuestionDtos.CategoryRequest request) {
        return ApiResponse.ok(questionService.createCategory(request));
    }

    @PutMapping("/categories/{id}")
    public ApiResponse<CategoryEntity> updateCategory(@PathVariable Long id, @Valid @RequestBody QuestionDtos.CategoryRequest request) {
        return ApiResponse.ok(questionService.updateCategory(id, request));
    }

    @DeleteMapping("/categories/{id}")
    public ApiResponse<Void> deleteCategory(@PathVariable Long id) {
        questionService.deleteCategory(id);
        return ApiResponse.ok();
    }

    @GetMapping("/questions")
    public ApiResponse<QuestionDtos.QuestionListResponse> listQuestions(
            @AuthenticationPrincipal UserPrincipal admin,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword
    ) {
        return ApiResponse.ok(questionService.listQuestions(admin.id(), categoryId, null, keyword));
    }

    @PostMapping("/questions")
    public ApiResponse<QuestionEntity> createQuestion(@Valid @RequestBody QuestionDtos.AdminQuestionRequest request) {
        return ApiResponse.ok(questionService.createQuestion(request));
    }

    @PutMapping("/questions/{id}")
    public ApiResponse<QuestionEntity> updateQuestion(@PathVariable Long id, @Valid @RequestBody QuestionDtos.AdminQuestionRequest request) {
        return ApiResponse.ok(questionService.updateQuestion(id, request));
    }

    @DeleteMapping("/questions/{id}")
    public ApiResponse<Void> deleteQuestion(@PathVariable Long id) {
        questionService.deleteQuestion(id);
        return ApiResponse.ok();
    }
}
