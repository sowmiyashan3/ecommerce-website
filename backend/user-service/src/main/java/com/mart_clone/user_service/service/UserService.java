package com.mart_clone.user_service.service;

import com.mart_clone.common.client.ServiceClient;
import com.mart_clone.common.web.ApiException;
import com.mart_clone.user_service.dto.UserAddressDTO;
import com.mart_clone.user_service.dto.UserProfileDTO;
import com.mart_clone.user_service.model.UserAddress;
import com.mart_clone.user_service.repository.UserAddressRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserAddressRepository addressRepository;
    private final ServiceClient serviceClient;

    /**
     * Name and email live in auth-service, addresses live here. We ask auth-service
     * over HTTP (forwarding the user's token) and combine the two.
     */
    public UserProfileDTO getUserProfile(Long userId) {
        UserProfileDTO profile = serviceClient.get("auth", "/user/" + userId, UserProfileDTO.class);
        if (profile == null) {
            throw ApiException.notFound("User not found");
        }
        profile.setAddresses(getAddressesByUserId(userId));
        return profile;
    }

    public List<UserAddressDTO> getAddressesByUserId(Long userId) {
        return addressRepository.findByUserIdOrderByIsDefaultDesc(userId).stream()
            .map(this::convertToDTO)
            .toList();
    }

    public UserAddressDTO getAddress(Long userId, Long addressId) {
        return convertToDTO(ownedAddress(userId, addressId));
    }

    @Transactional
    public UserAddressDTO addAddress(Long userId, UserAddressDTO dto) {
        boolean makeDefault = Boolean.TRUE.equals(dto.getIsDefault())
            || addressRepository.findByUserId(userId).isEmpty();
        if (makeDefault) {
            clearDefault(userId, null);
        }
        UserAddress address = UserAddress.builder()
            .userId(userId)
            .addressLine1(dto.getAddressLine1())
            .addressLine2(dto.getAddressLine2())
            .city(dto.getCity())
            .state(dto.getState())
            .zipCode(dto.getZipCode())
            .country(dto.getCountry())
            .isDefault(makeDefault)
            .build();
        return convertToDTO(addressRepository.save(address));
    }

    @Transactional
    public UserAddressDTO updateAddress(Long userId, Long addressId, UserAddressDTO dto) {
        UserAddress address = ownedAddress(userId, addressId);
        if (Boolean.TRUE.equals(dto.getIsDefault())) {
            clearDefault(userId, addressId);
        }
        address.setAddressLine1(dto.getAddressLine1());
        address.setAddressLine2(dto.getAddressLine2());
        address.setCity(dto.getCity());
        address.setState(dto.getState());
        address.setZipCode(dto.getZipCode());
        address.setCountry(dto.getCountry());
        address.setIsDefault(Boolean.TRUE.equals(dto.getIsDefault()));
        return convertToDTO(addressRepository.save(address));
    }

    @Transactional
    public void deleteAddress(Long userId, Long addressId) {
        addressRepository.delete(ownedAddress(userId, addressId));
    }

    /** Looks up an address and hides other users' addresses behind a 404. */
    private UserAddress ownedAddress(Long userId, Long addressId) {
        return addressRepository.findById(addressId)
            .filter(a -> a.getUserId().equals(userId))
            .orElseThrow(() -> ApiException.notFound("Address not found"));
    }

    private void clearDefault(Long userId, Long exceptId) {
        addressRepository.findByUserId(userId).forEach(addr -> {
            if (!addr.getId().equals(exceptId) && Boolean.TRUE.equals(addr.getIsDefault())) {
                addr.setIsDefault(false);
            }
        });
    }

    private UserAddressDTO convertToDTO(UserAddress address) {
        return UserAddressDTO.builder()
            .id(address.getId())
            .addressLine1(address.getAddressLine1())
            .addressLine2(address.getAddressLine2())
            .city(address.getCity())
            .state(address.getState())
            .zipCode(address.getZipCode())
            .country(address.getCountry())
            .isDefault(address.getIsDefault())
            .build();
    }
}
