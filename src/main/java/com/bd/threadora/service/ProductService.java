package com.bd.threadora.service;


import com.bd.threadora.dto.product.*;
import com.bd.threadora.entity.*;
import com.bd.threadora.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductImageRepository productImageRepository;
    private final ProductVariantRepository productVariantRepository;
    private final StockMovementRepository stockMovementRepository;
    private final FileStorageService fileStorageService;

    // ---------------- Product (design) CRUD ----------------

    @Transactional
    public ProductResponse create(ProductRequest request) {
        Category category = null;
        if (request.getCategoryId() != null) {
            category = categoryRepository.findById(request.getCategoryId())
                    .orElseThrow(() -> new IllegalArgumentException("Category not found"));
        }

        String slug = ensureUniqueSlug(SlugUtil.toSlug(request.getName()));

        Product product = Product.builder()
                .name(request.getName())
                .slug(slug)
                .styleCode(request.getStyleCode())
                .description(request.getDescription())
                .brand(request.getBrand())
                .category(category)
                .basePrice(request.getBasePrice())
                .discountPrice(request.getDiscountPrice())
                .status(request.getStatus() != null ? request.getStatus() : "DRAFT")
                .build();

        product = productRepository.save(product);

        // create any variants supplied at creation time (optional - more can be added later)
        if (request.getVariants() != null) {
            for (ProductVariantRequest variantRequest : request.getVariants()) {
                createVariantInternal(product, variantRequest);
            }
        }

        return toResponse(productRepository.findById(product.getId()).orElseThrow());
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + id));

        Category category = null;
        if (request.getCategoryId() != null) {
            category = categoryRepository.findById(request.getCategoryId())
                    .orElseThrow(() -> new IllegalArgumentException("Category not found"));
        }

        product.setName(request.getName());
        product.setStyleCode(request.getStyleCode());
        product.setDescription(request.getDescription());
        product.setBrand(request.getBrand());
        product.setCategory(category);
        product.setBasePrice(request.getBasePrice());
        product.setDiscountPrice(request.getDiscountPrice());
        if (request.getStatus() != null) {
            product.setStatus(request.getStatus());
        }

        return toResponse(productRepository.save(product));
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + id));
        return toResponse(product);
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> searchActive(Long categoryId, String keyword, Pageable pageable) {
        return productRepository.searchActive(categoryId, keyword, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> searchAdmin(String keyword, Pageable pageable) {
        if (!StringUtils.hasText(keyword)) {
            return productRepository.findAll(pageable)
                    .map(this::toResponse);
        }

        return productRepository.searchAdmin(keyword.trim(), pageable)
                .map(this::toResponse);
    }

    @Transactional
    public void delete(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + id));

        // clean up image files from disk before removing DB rows (cascades to variants/images)
        product.getImages().forEach(img -> fileStorageService.deleteProductImage(img.getImageUrl()));

        productRepository.delete(product);
    }

    // ---------------- Variant (color+size) management ----------------

    @Transactional
    public ProductResponse addVariant(Long productId, ProductVariantRequest request) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));

        createVariantInternal(product, request);

        return toResponse(productRepository.findById(productId).orElseThrow());
    }

    private void createVariantInternal(Product product, ProductVariantRequest request) {
        if (productVariantRepository.existsBySku(request.getSku())) {
            throw new IllegalArgumentException("Variant SKU already exists: " + request.getSku());
        }
        if (productVariantRepository.existsByProductIdAndColorAndSize(
                product.getId(), request.getColor(), request.getSize())) {
            throw new IllegalArgumentException(
                    "This product already has a variant with that color/size combination");
        }

        ProductVariant variant = ProductVariant.builder()
                .product(product)
                .color(request.getColor())
                .size(request.getSize())
                .sku(request.getSku())
                .priceOverride(request.getPriceOverride())
                .quantity(request.getInitialStock() != null ? request.getInitialStock() : 0)
                .reservedQuantity(0)
                .reorderLevel(request.getReorderLevel() != null ? request.getReorderLevel() : 5)
                .active(request.isActive())
                .build();

        variant = productVariantRepository.save(variant);

        if (variant.getQuantity() > 0) {
            logStockMovement(variant, variant.getQuantity(), "RESTOCK", null, "Initial stock on variant creation");
        }
    }

    @Transactional
    public ProductResponse updateVariant(Long productId, Long variantId, ProductVariantRequest request) {
        ProductVariant variant = productVariantRepository.findById(variantId)
                .orElseThrow(() -> new IllegalArgumentException("Variant not found: " + variantId));

        if (!variant.getProduct().getId().equals(productId)) {
            throw new IllegalArgumentException("Variant does not belong to this product");
        }

        if (!variant.getSku().equals(request.getSku()) && productVariantRepository.existsBySku(request.getSku())) {
            throw new IllegalArgumentException("Variant SKU already exists: " + request.getSku());
        }

        variant.setColor(request.getColor());
        variant.setSize(request.getSize());
        variant.setSku(request.getSku());
        variant.setPriceOverride(request.getPriceOverride());
        variant.setReorderLevel(request.getReorderLevel() != null ? request.getReorderLevel() : variant.getReorderLevel());
        variant.setActive(request.isActive());
        // NOTE: quantity is intentionally NOT editable here - use adjustStock() so every
        // change goes through the audited reserve/confirm/release/adjust pathway.

        productVariantRepository.save(variant);

        return toResponse(productRepository.findById(productId).orElseThrow());
    }

    @Transactional
    public void deleteVariant(Long productId, Long variantId) {
        ProductVariant variant = productVariantRepository.findById(variantId)
                .orElseThrow(() -> new IllegalArgumentException("Variant not found: " + variantId));

        if (!variant.getProduct().getId().equals(productId)) {
            throw new IllegalArgumentException("Variant does not belong to this product");
        }

        productVariantRepository.delete(variant);
    }

    // ---------------- Image handling ----------------

    @Transactional
    public ProductResponse addImage(Long productId, Long variantId, MultipartFile file, boolean setPrimary) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));

        ProductVariant variant = null;
        if (variantId != null) {
            variant = productVariantRepository.findById(variantId)
                    .orElseThrow(() -> new IllegalArgumentException("Variant not found: " + variantId));
            if (!variant.getProduct().getId().equals(productId)) {
                throw new IllegalArgumentException("Variant does not belong to this product");
            }
        }

        String imageUrl = fileStorageService.storeProductImage(file);

        if (setPrimary) {
            product.getImages().forEach(img -> img.setPrimary(false));
        }

        ProductImage image = ProductImage.builder()
                .product(product)
                .variant(variant)
                .imageUrl(imageUrl)
                .primary(setPrimary || product.getImages().isEmpty())
                .sortOrder(product.getImages().size())
                .build();

        productImageRepository.save(image);
        product.getImages().add(image);

        return toResponse(product);
    }

    @Transactional
    public void deleteImage(Long productId, Long imageId) {
        ProductImage image = productImageRepository.findById(imageId)
                .orElseThrow(() -> new IllegalArgumentException("Image not found: " + imageId));

        if (!image.getProduct().getId().equals(productId)) {
            throw new IllegalArgumentException("Image does not belong to this product");
        }

        fileStorageService.deleteProductImage(image.getImageUrl());
        productImageRepository.delete(image);
    }

    // ---------------- Stock handling (per variant) ----------------

    @Transactional
    public ProductResponse adjustStock(Long productId, Long variantId, StockAdjustRequest request) {
        ProductVariant variant = productVariantRepository.findByIdForUpdate(variantId)
                .orElseThrow(() -> new IllegalArgumentException("Variant not found: " + variantId));

        if (!variant.getProduct().getId().equals(productId)) {
            throw new IllegalArgumentException("Variant does not belong to this product");
        }

        int newQuantity = variant.getQuantity() + request.getChangeQty();
        if (newQuantity < 0) {
            throw new IllegalArgumentException("Resulting stock cannot be negative");
        }

        variant.setQuantity(newQuantity);
        productVariantRepository.save(variant);

        logStockMovement(variant, request.getChangeQty(), request.getReason(), null, request.getNote());

        return toResponse(productRepository.findById(productId).orElseThrow());
    }

    /**
     * Earmarks stock for a pending order without touching physical quantity - only
     * reserved_quantity moves. Called from OrderService at checkout time.
     */
    @Transactional
    public void reserveStock(Long variantId, int quantity, Long orderId) {
        ProductVariant variant = productVariantRepository.findByIdForUpdate(variantId)
                .orElseThrow(() -> new IllegalStateException("Variant not found: " + variantId));

        if (variant.getAvailableQuantity() < quantity) {
            throw new IllegalStateException(
                    "Insufficient stock for " + variant.getSku() + " (available: " + variant.getAvailableQuantity() + ")");
        }

        variant.setReservedQuantity(variant.getReservedQuantity() + quantity);
        productVariantRepository.save(variant);
    }

    /**
     * Called when a payment succeeds (or a COD order is placed) - moves the reservation
     * into an actual physical deduction and logs it for audit.
     */
    @Transactional
    public void confirmStockDeduction(Long variantId, int quantity, Long orderId) {
        ProductVariant variant = productVariantRepository.findByIdForUpdate(variantId)
                .orElseThrow(() -> new IllegalStateException("Variant not found: " + variantId));

        variant.setQuantity(variant.getQuantity() - quantity);
        variant.setReservedQuantity(Math.max(0, variant.getReservedQuantity() - quantity));
        productVariantRepository.save(variant);

        logStockMovement(variant, -quantity, "ORDER", orderId, "Stock deducted for confirmed order #" + orderId);
    }

    /**
     * Called when a pending order is cancelled or payment fails before ever being
     * confirmed - simply frees the reservation, physical quantity untouched.
     */
    @Transactional
    public void releaseReservedStock(Long variantId, int quantity, Long orderId) {
        ProductVariant variant = productVariantRepository.findByIdForUpdate(variantId)
                .orElseThrow(() -> new IllegalStateException("Variant not found: " + variantId));

        variant.setReservedQuantity(Math.max(0, variant.getReservedQuantity() - quantity));
        productVariantRepository.save(variant);
    }

    /**
     * Called when an ALREADY CONFIRMED order is later cancelled/returned - physical
     * quantity was deducted at confirm time, so it must be added back and logged.
     */
    @Transactional
    public void restoreStockForCancelledOrder(Long variantId, int quantity, Long orderId) {
        ProductVariant variant = productVariantRepository.findByIdForUpdate(variantId)
                .orElseThrow(() -> new IllegalStateException("Variant not found: " + variantId));

        variant.setQuantity(variant.getQuantity() + quantity);
        productVariantRepository.save(variant);

        logStockMovement(variant, quantity, "RETURN", orderId, "Stock restored for cancelled/returned order #" + orderId);
    }

    private void logStockMovement(ProductVariant variant, int changeQty, String reason, Long referenceId, String note) {
        StockMovement movement = StockMovement.builder()
                .variant(variant)
                .changeQty(changeQty)
                .reason(reason)
                .referenceId(referenceId)
                .note(note)
                .build();
        stockMovementRepository.save(movement);
    }

    private String ensureUniqueSlug(String baseSlug) {
        String slug = baseSlug;
        int counter = 1;
        while (productRepository.existsBySlug(slug)) {
            slug = baseSlug + "-" + counter;
            counter++;
        }
        return slug;
    }

    private ProductResponse toResponse(Product p) {
        List<ProductResponse.ProductImageDto> imageDtos = p.getImages() == null ? List.of() :
                p.getImages().stream()
                        .map(img -> ProductResponse.ProductImageDto.builder()
                                .id(img.getId())
                                .variantId(img.getVariant() != null ? img.getVariant().getId() : null)
                                .imageUrl(img.getImageUrl())
                                .primary(img.isPrimary())
                                .sortOrder(img.getSortOrder())
                                .build())
                        .toList();

        List<ProductVariant> variants = p.getVariants() == null ? List.of() : p.getVariants();

        List<ProductVariantResponse> variantDtos = variants.stream()
                .map(v -> ProductVariantResponse.builder()
                        .id(v.getId())
                        .color(v.getColor())
                        .size(v.getSize())
                        .sku(v.getSku())
                        .effectivePrice(v.getEffectivePrice())
                        .quantity(v.getQuantity())
                        .reservedQuantity(v.getReservedQuantity())
                        .availableQuantity(v.getAvailableQuantity())
                        .reorderLevel(v.getReorderLevel())
                        .active(v.isActive())
                        .build())
                .toList();

        int totalAvailable = variants.stream().mapToInt(ProductVariant::getAvailableQuantity).sum();

        List<String> colors = variants.stream()
                .map(ProductVariant::getColor)
                .filter(c -> c != null && !c.isBlank())
                .distinct()
                .toList();

        List<String> sizes = variants.stream()
                .map(ProductVariant::getSize)
                .filter(s -> s != null && !s.isBlank())
                .distinct()
                .toList();

        return ProductResponse.builder()
                .id(p.getId())
                .name(p.getName())
                .slug(p.getSlug())
                .styleCode(p.getStyleCode())
                .description(p.getDescription())
                .brand(p.getBrand())
                .categoryId(p.getCategory() != null ? p.getCategory().getId() : null)
                .categoryName(p.getCategory() != null ? p.getCategory().getName() : null)
                .basePrice(p.getBasePrice())
                .discountPrice(p.getDiscountPrice())
                .status(p.getStatus())
                .images(imageDtos)
                .variants(variantDtos)
                .totalAvailableQuantity(totalAvailable)
                .availableColors(colors)
                .availableSizes(sizes)
                .build();
    }
}
