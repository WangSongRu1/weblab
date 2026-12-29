package com.eduadmin.dto;

public record LoginResponse(String token, String role, String realName, Long userId, Long refId) {
}
