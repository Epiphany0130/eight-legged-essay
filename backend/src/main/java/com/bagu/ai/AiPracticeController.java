package com.bagu.ai;

import com.bagu.common.ApiResponse;
import com.bagu.security.UserPrincipal;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/api/questions/{questionId}")
public class AiPracticeController {
    private final PracticeEvaluationService evaluationService;
    private final TutorChatService tutorChatService;

    public AiPracticeController(PracticeEvaluationService evaluationService, TutorChatService tutorChatService) {
        this.evaluationService = evaluationService;
        this.tutorChatService = tutorChatService;
    }

    @PostMapping("/evaluate")
    public ApiResponse<AiDtos.AttemptResponse> evaluate(
            @AuthenticationPrincipal UserPrincipal user,
            @PathVariable Long questionId,
            @Valid @RequestBody AiDtos.EvaluateRequest request
    ) {
        return ApiResponse.ok(evaluationService.evaluate(user.id(), questionId, request));
    }

    @GetMapping("/attempts")
    public ApiResponse<List<AiDtos.AttemptResponse>> attempts(
            @AuthenticationPrincipal UserPrincipal user,
            @PathVariable Long questionId
    ) {
        return ApiResponse.ok(evaluationService.listAttempts(user.id(), questionId));
    }

    @GetMapping("/tutor/messages")
    public ApiResponse<List<AiDtos.TutorMessageDto>> tutorMessages(
            @AuthenticationPrincipal UserPrincipal user,
            @PathVariable Long questionId
    ) {
        return ApiResponse.ok(tutorChatService.listMessages(user.id(), questionId));
    }

    @PostMapping(value = "/tutor/chat", produces = "text/event-stream;charset=UTF-8")
    public SseEmitter tutorChat(
            @AuthenticationPrincipal UserPrincipal user,
            @PathVariable Long questionId,
            @RequestBody(required = false) AiDtos.TutorChatRequest request,
            HttpServletResponse response
    ) {
        response.setCharacterEncoding("UTF-8");
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader("Cache-Control", "no-cache");
        String msg = request != null ? request.message() : null;
        return tutorChatService.startStreamChat(user.id(), questionId, msg);
    }

    @DeleteMapping("/tutor/messages")
    public ApiResponse<Void> resetTutor(
            @AuthenticationPrincipal UserPrincipal user,
            @PathVariable Long questionId
    ) {
        tutorChatService.resetSession(user.id(), questionId);
        return ApiResponse.ok();
    }
}
