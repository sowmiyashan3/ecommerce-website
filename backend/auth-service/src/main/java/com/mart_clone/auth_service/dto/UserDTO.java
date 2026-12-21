package com.mart_clone.auth_service.dto;

import java.time.LocalDateTime;
import java.util.Set;

public record UserDTO(Long id, String email, String firstName, String lastName, String phone,
                      Set<String> roles, LocalDateTime createdAt) {
}
