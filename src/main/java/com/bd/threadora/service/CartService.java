package com.bd.threadora.service;


import com.bd.threadora.dto.cart.AddCartItemRequest;
import com.bd.threadora.dto.cart.CartResponse;
import com.bd.threadora.entity.*;
import com.bd.threadora.repository.CartItemRepository;
import com.bd.threadora.repository.CartRepository;
import com.bd.threadora.repository.ProductVariantRepository;
import com.bd.threadora.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductVariantRepository productVariantRepository;
    private final UserRepository userRepository;

    @Transactional
    public CartResponse addItem(Long userId, AddCartItemRequest request) {
        Cart cart = getOrCreateCart(userId);

        ProductVariant variant = productVariantRepository.findById(request.getVariantId())
                .orElseThrow(() -> new IllegalArgumentException("Product variant not found"));

        Product product = variant.getProduct();
        if (!"ACTIVE".equals(product.getStatus())) {
            throw new IllegalArgumentException("This product is not available for purchase");
        }
        if (!variant.isActive()) {
            throw new IllegalArgumentException("This color/size is not currently available");
        }

        var existing = cartItemRepository.findByCartIdAndVariantId(cart.getId(), variant.getId());

        if (existing.isPresent()) {
            CartItem item = existing.get();
            item.setQuantity(item.getQuantity() + request.getQuantity());
            cartItemRepository.save(item);
        } else {
            BigDecimal price = product.getDiscountPrice() != null
                    ? product.getDiscountPrice()
                    : variant.getEffectivePrice();

            CartItem item = CartItem.builder()
                    .cart(cart)
                    .variant(variant)
                    .quantity(request.getQuantity())
                    .unitPrice(price)
                    .build();
            cartItemRepository.save(item);
        }

        return getCart(userId);
    }

    @Transactional
    public CartResponse updateItemQuantity(Long userId, Long itemId, int quantity) {
        Cart cart = getOrCreateCart(userId);
        CartItem item = cartItemRepository.findById(itemId)
                .orElseThrow(() -> new IllegalArgumentException("Cart item not found"));

        if (!item.getCart().getId().equals(cart.getId())) {
            throw new IllegalArgumentException("This cart item does not belong to the current user");
        }

        item.setQuantity(quantity);
        cartItemRepository.save(item);

        return getCart(userId);
    }

    @Transactional
    public CartResponse removeItem(Long userId, Long itemId) {
        Cart cart = getOrCreateCart(userId);
        CartItem item = cartItemRepository.findById(itemId)
                .orElseThrow(() -> new IllegalArgumentException("Cart item not found"));

        if (!item.getCart().getId().equals(cart.getId())) {
            throw new IllegalArgumentException("This cart item does not belong to the current user");
        }

        cartItemRepository.delete(item);
        return getCart(userId);
    }

    @Transactional
    public void clearCart(Long userId) {
        Cart cart = getOrCreateCart(userId);
        cart.getItems().clear();
        cartRepository.save(cart);
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(Long userId) {
        Cart cart = getOrCreateCart(userId);

        var itemDtos = cart.getItems().stream()
                .map(item -> {
                    ProductVariant v = item.getVariant();
                    Product p = v.getProduct();

                    // prefer a variant-specific photo, fall back to the product's general image
                    String imageUrl = p.getImages().stream()
                            .filter(img -> img.getVariant() != null && img.getVariant().getId().equals(v.getId()))
                            .findFirst()
                            .or(() -> p.getImages().stream().findFirst())
                            .map(ProductImage::getImageUrl)
                            .orElse(null);

                    return CartResponse.CartItemDto.builder()
                            .id(item.getId())
                            .variantId(v.getId())
                            .productId(p.getId())
                            .productName(p.getName())
                            .color(v.getColor())
                            .size(v.getSize())
                            .sku(v.getSku())
                            .productImageUrl(imageUrl)
                            .unitPrice(item.getUnitPrice())
                            .quantity(item.getQuantity())
                            .lineTotal(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                            .availableQuantity(v.getAvailableQuantity())
                            .build();
                })
                .toList();

        BigDecimal subtotal = itemDtos.stream()
                .map(CartResponse.CartItemDto::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return CartResponse.builder()
                .cartId(cart.getId())
                .items(itemDtos)
                .subtotal(subtotal)
                .build();
    }

    private Cart getOrCreateCart(Long userId) {
        return cartRepository.findByUserId(userId).orElseGet(() -> {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new IllegalArgumentException("User not found"));
            Cart newCart = Cart.builder().user(user).build();
            return cartRepository.save(newCart);
        });
    }
}
