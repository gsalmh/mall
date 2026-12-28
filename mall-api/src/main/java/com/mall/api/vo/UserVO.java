package com.mall.api.vo;

import com.mall.api.entity.User;

import java.time.LocalDateTime;

public record UserVO(Long id, String username, String nickname, String phone, String avatar,
                     String role, Integer status, LocalDateTime createTime) {

    public static UserVO from(User u) {
        return new UserVO(u.getId(), u.getUsername(), u.getNickname(), u.getPhone(), u.getAvatar(),
                u.getRole(), u.getStatus(), u.getCreateTime());
    }
}
