package com.mart_clone.order_service.dto;

/** The fields we need from user-service's UserAddressDTO. */
public record AddressInfo(Long id, String addressLine1, String addressLine2, String city, String state,
                          String zipCode, String country) {
}
