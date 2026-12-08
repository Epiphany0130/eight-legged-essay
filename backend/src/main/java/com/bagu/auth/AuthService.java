package com.bagu.auth;

import com.bagu.common.ApiException;
import com.bagu.config.AppProperties;
import com.bagu.security.JwtService;
import com.bagu.security.UserPrincipal;
import com.bagu.user.UserEntity;
import com.bagu.user.UserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class AuthService {
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AppProperties properties;

    public AuthService(UserMapper userMapper, PasswordEncoder passwordEncoder, JwtService jwtService, AppProperties properties) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.properties = properties;
    }

    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
        String expectedInvite = properties.getAuth().getRegisterInviteCode();
        if (expectedInvite == null || expectedInvite.isBlank() || !expectedInvite.equals(request.inviteCode().trim())) {
            throw ApiException.badRequest("邀请码无效");
        }
        String username = request.username().trim();
        Long existing = userMapper.selectCount(new LambdaQueryWrapper<UserEntity>().eq(UserEntity::getUsername, username));
        if (existing != null && existing > 0) {
            throw ApiException.badRequest("用户名已存在");
        }
        UserEntity user = new UserEntity();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole("USER");
        user.setBonusCredits(0);
        user.setEnabled(true);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.insert(user);

        UserPrincipal principal = new UserPrincipal(user.getId(), user.getUsername(), user.getRole());
        return new AuthDtos.AuthResponse(
                jwtService.generateToken(principal),
                new AuthDtos.UserInfo(user.getId(), user.getUsername(), user.getRole())
        );
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        UserEntity user = userMapper.selectOne(
                new LambdaQueryWrapper<UserEntity>().eq(UserEntity::getUsername, request.username().trim())
        );
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("用户名或密码错误");
        }
        if (Boolean.FALSE.equals(user.getEnabled())) {
            throw ApiException.forbidden("该账号已被管理员禁用");
        }
        UserPrincipal principal = new UserPrincipal(user.getId(), user.getUsername(), user.getRole());
        return new AuthDtos.AuthResponse(
                jwtService.generateToken(principal),
                new AuthDtos.UserInfo(user.getId(), user.getUsername(), user.getRole())
        );
    }

    public void ensureAdminUser(String username, String rawPassword) {
        if (username == null || username.isBlank() || rawPassword == null || rawPassword.isBlank()) {
            return;
        }
        UserEntity existing = userMapper.selectOne(
                new LambdaQueryWrapper<UserEntity>().eq(UserEntity::getUsername, username)
        );
        if (existing == null) {
            UserEntity admin = new UserEntity();
            admin.setUsername(username);
            admin.setPasswordHash(passwordEncoder.encode(rawPassword));
            admin.setRole("ADMIN");
            admin.setBonusCredits(0);
            admin.setEnabled(true);
            admin.setCreatedAt(LocalDateTime.now());
            admin.setUpdatedAt(LocalDateTime.now());
            userMapper.insert(admin);
        }
    }
}
