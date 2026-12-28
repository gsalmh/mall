package com.mall.api.security;

public class LoginUser {
    private final Long id;
    private final String username;
    private final String role;

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    public LoginUser(Long id, String username, String role) {
        this.id = id;
        this.username = username;
        this.role = role;
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    public static Long currentUserId() {
        LoginUser user = HOLDER.get();
        return user == null ? null : user.id;
    }

    public static void clear() {
        HOLDER.remove();
    }

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getRole() {
        return role;
    }
}
