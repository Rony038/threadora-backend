package com.bd.threadora.controller;


import com.bd.threadora.dto.cart.AddCartItemRequest;
import com.bd.threadora.dto.cart.CartResponse;
import com.bd.threadora.dto.cart.UpdateCartItemRequest;
import com.bd.threadora.security.CurrentUserProvider;
import com.bd.threadora.service.CartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
@Tag(name = "Cart", description = "Authenticated customer's shopping cart")
@SecurityRequirement(name = "bearerAuth")
public class CartController {

    private final CartService cartService;
    private final CurrentUserProvider currentUserProvider;

    @Operation(summary = "Get the current user's cart")
    @GetMapping
    public ResponseEntity<CartResponse> getCart() {
        return ResponseEntity.ok(cartService.getCart(currentUserProvider.getCurrentUserId()));
    }

    @Operation(summary = "Add a product to the cart", description = "If the product is already in the cart, quantities are added together.")
    @PostMapping("/items")
    public ResponseEntity<CartResponse> addItem(@Valid @RequestBody AddCartItemRequest request) {
        return ResponseEntity.ok(cartService.addItem(currentUserProvider.getCurrentUserId(), request));
    }

    @Operation(summary = "Set a cart item's quantity")
    @PutMapping("/items/{itemId}")
    public ResponseEntity<CartResponse> updateItem(@PathVariable Long itemId,
                                                    @Valid @RequestBody UpdateCartItemRequest request) {
        return ResponseEntity.ok(cartService.updateItemQuantity(
                currentUserProvider.getCurrentUserId(), itemId, request.getQuantity()));
    }

    @Operation(summary = "Remove one item from the cart")
    @DeleteMapping("/items/{itemId}")
    public ResponseEntity<CartResponse> removeItem(@PathVariable Long itemId) {
        return ResponseEntity.ok(cartService.removeItem(currentUserProvider.getCurrentUserId(), itemId));
    }

    @Operation(summary = "Clear the entire cart")
    @DeleteMapping
    public ResponseEntity<Void> clearCart() {
        cartService.clearCart(currentUserProvider.getCurrentUserId());
        return ResponseEntity.noContent().build();
    }
}
