package com.bd.threadora.dto.address;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddressResponse {
    private Long id;
    private String label;
    private String recipientName;
    private String phone;
    private String addressLine;
    private String city;
    private String district;
    private String postalCode;
    private boolean isDefault;
}
