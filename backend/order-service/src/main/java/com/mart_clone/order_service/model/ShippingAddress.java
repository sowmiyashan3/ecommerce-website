package com.mart_clone.order_service.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Embeddable
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShippingAddress {
    @Column(name = "ship_full_name")
    private String fullName;
    @Column(name = "ship_phone", length = 20)
    private String phone;
    @Column(name = "ship_address_line1")
    private String addressLine1;
    @Column(name = "ship_city")
    private String city;
    @Column(name = "ship_state")
    private String state;
    @Column(name = "ship_zip_code", length = 20)
    private String zipCode;
    @Column(name = "ship_country")
    private String country;
}
