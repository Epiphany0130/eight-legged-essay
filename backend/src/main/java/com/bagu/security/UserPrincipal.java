package com.bagu.security;

public record UserPrincipal(Long id, String username, String role) {
    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role);
    }
}
