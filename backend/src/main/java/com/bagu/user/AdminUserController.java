package com.bagu.user;

import com.bagu.ai.AiRateLimiter;
import com.bagu.common.ApiException;
import com.bagu.common.ApiResponse;
import com.bagu.security.UserPrincipal;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {
    private final UserMapper userMapper;
    private final AiRateLimiter rateLimiter;

    public AdminUserController(UserMapper userMapper, AiRateLimiter rateLimiter) {
        this.userMapper = userMapper;
        this.rateLimiter = rateLimiter;
    }

    public record AdminUserView(
            Long id,
            String username,
            String role,
            boolean enabled,
            int dailyLimit,
            int usedToday,
            int bonusCredits,
            int remainingToday,
            LocalDateTime createdAt
    ) {}

    public record TopUpCreditsRequest(
            @NotNull(message = "积分变动值不能为空")
            @Min(value = -10000, message = "单次扣减不能超过 10000")
            @Max(value = 10000, message = "单次补充不能超过 10000")
            Integer delta
    ) {}

    public record UpdateStatusRequest(
            @NotNull(message = "状态不能为空")
            Boolean enabled
    ) {}

    @GetMapping
    public ApiResponse<List<AdminUserView>> listUsers() {
        List<UserEntity> users = userMapper.selectList(
                new LambdaQueryWrapper<UserEntity>().orderByAsc(UserEntity::getId)
        );
        return ApiResponse.ok(users.stream().map(this::toView).toList());
    }

    @PostMapping("/{id}/credits")
    public ApiResponse<AdminUserView> adjustCredits(
            @PathVariable Long id,
            @Valid @RequestBody TopUpCreditsRequest req
    ) {
        UserEntity user = userMapper.selectById(id);
        if (user == null) {
            throw ApiException.notFound("用户不存在");
        }
        int current = user.getBonusCredits() != null ? user.getBonusCredits() : 0;
        int next = Math.max(0, current + req.delta());
        user.setBonusCredits(next);
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        return ApiResponse.ok(toView(user));
    }

    @PutMapping("/{id}/status")
    public ApiResponse<AdminUserView> updateStatus(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long id,
            @Valid @RequestBody UpdateStatusRequest req
    ) {
        UserEntity user = userMapper.selectById(id);
        if (user == null) {
            throw ApiException.notFound("用户不存在");
        }
        if (user.getId().equals(admin.id()) || "ADMIN".equalsIgnoreCase(user.getRole())) {
            throw ApiException.badRequest("不能禁用管理员账号");
        }
        user.setEnabled(req.enabled());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        return ApiResponse.ok(toView(user));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteUser(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long id
    ) {
        UserEntity user = userMapper.selectById(id);
        if (user == null) {
            throw ApiException.notFound("用户不存在");
        }
        if (user.getId().equals(admin.id()) || "ADMIN".equalsIgnoreCase(user.getRole())) {
            throw ApiException.badRequest("不能删除管理员账号");
        }
        userMapper.deleteById(id);
        return ApiResponse.ok();
    }

    private AdminUserView toView(UserEntity u) {
        AiRateLimiter.QuotaStatus q = rateLimiter.getQuotaStatus(u.getId());
        return new AdminUserView(
                u.getId(),
                u.getUsername(),
                u.getRole(),
                !Boolean.FALSE.equals(u.getEnabled()),
                q.dailyLimit(),
                q.usedToday(),
                q.bonusCredits(),
                q.remainingToday(),
                u.getCreatedAt()
        );
    }
}
