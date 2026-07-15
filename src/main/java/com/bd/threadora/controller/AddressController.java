package com.bd.threadora.controller;


import com.bd.threadora.dto.address.AddressRequest;
import com.bd.threadora.dto.address.AddressResponse;
import com.bd.threadora.security.CurrentUserProvider;
import com.bd.threadora.service.AddressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
@RequiredArgsConstructor
@Tag(name = "Addresses", description = "Authenticated customer's saved shipping addresses")
@SecurityRequirement(name = "bearerAuth")
public class AddressController {

    private final AddressService addressService;
    private final CurrentUserProvider currentUserProvider;

    @Operation(summary = "List the current user's addresses")
    @GetMapping
    public ResponseEntity<List<AddressResponse>> getMyAddresses() {
        Long userId = currentUserProvider.getCurrentUserId();
        return ResponseEntity.ok(addressService.getMyAddresses(userId));
    }

    @Operation(summary = "Add a new address")
    @PostMapping
    public ResponseEntity<AddressResponse> create(@Valid @RequestBody AddressRequest request) {
        Long userId = currentUserProvider.getCurrentUserId();
        return ResponseEntity.ok(addressService.create(userId, request));
    }

    @Operation(summary = "Update an address")
    @PutMapping("/{id}")
    public ResponseEntity<AddressResponse> update(@PathVariable Long id,
                                                   @Valid @RequestBody AddressRequest request) {
        Long userId = currentUserProvider.getCurrentUserId();
        return ResponseEntity.ok(addressService.update(userId, id, request));
    }

    @Operation(summary = "Delete an address")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        Long userId = currentUserProvider.getCurrentUserId();
        addressService.delete(userId, id);
        return ResponseEntity.noContent().build();
    }
}
