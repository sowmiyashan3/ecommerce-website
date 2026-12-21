package com.mart_clone.user_service.controller;

import com.mart_clone.common.security.CurrentUser;
import com.mart_clone.common.web.MessageResponse;
import com.mart_clone.user_service.dto.UserAddressDTO;
import com.mart_clone.user_service.dto.UserProfileDTO;
import com.mart_clone.user_service.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// User endpoints, you can only access your own data
@RestController
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/{userId}/profile")
    public UserProfileDTO getUserProfile(@PathVariable Long userId) {
        CurrentUser.requireSelf(userId);
        return userService.getUserProfile(userId);
    }

    @GetMapping("/{userId}/addresses")
    public List<UserAddressDTO> getAddresses(@PathVariable Long userId) {
        CurrentUser.requireSelf(userId);
        return userService.getAddressesByUserId(userId);
    }

    @GetMapping("/{userId}/addresses/{addressId}")
    public UserAddressDTO getAddress(@PathVariable Long userId, @PathVariable Long addressId) {
        CurrentUser.requireSelf(userId);
        return userService.getAddress(userId, addressId);
    }

    @PostMapping("/{userId}/addresses")
    public UserAddressDTO addAddress(@PathVariable Long userId, @Valid @RequestBody UserAddressDTO dto) {
        CurrentUser.requireSelf(userId);
        return userService.addAddress(userId, dto);
    }

    @PutMapping("/{userId}/addresses/{addressId}")
    public UserAddressDTO updateAddress(@PathVariable Long userId, @PathVariable Long addressId,
                                        @Valid @RequestBody UserAddressDTO dto) {
        CurrentUser.requireSelf(userId);
        return userService.updateAddress(userId, addressId, dto);
    }

    @DeleteMapping("/{userId}/addresses/{addressId}")
    public ResponseEntity<Void> deleteAddress(@PathVariable Long userId, @PathVariable Long addressId) {
        CurrentUser.requireSelf(userId);
        userService.deleteAddress(userId, addressId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/health")
    public MessageResponse health() {
        return new MessageResponse("User service is running");
    }
}
