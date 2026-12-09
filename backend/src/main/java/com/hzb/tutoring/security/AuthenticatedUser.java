package com.hzb.tutoring.security;

import com.hzb.tutoring.domain.Enums;

public record AuthenticatedUser(Long id, String username, String displayName, Enums.Role role) {}

