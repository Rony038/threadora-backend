package com.bd.threadora.controller;


import com.bd.threadora.dto.product.ProductRequest;
import com.bd.threadora.dto.product.ProductResponse;
import com.bd.threadora.dto.product.ProductVariantRequest;
import com.bd.threadora.dto.product.StockAdjustRequest;
import com.bd.threadora.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
@Tag(name = "Products", description = "Storefront browsing (public) and admin catalog management")
public class ProductController {

    private final ProductService productService;

    // ---------- Public (storefront) ----------

    @Operation(summary = "Browse active products", description = "Public storefront listing, optionally filtered by category and keyword.")
    @SecurityRequirements
    @GetMapping("/api/products")
    public ResponseEntity<Page<ProductResponse>> browse(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(productService.searchActive(categoryId, keyword, pageable));
    }

    @Operation(summary = "Get one active product by id", description = "Response includes all its variants (color/size/stock) for building a size/color picker.")
    @SecurityRequirements
    @GetMapping("/api/products/{id}")
    public ResponseEntity<ProductResponse> getProduct(@PathVariable Long id) {
        return ResponseEntity.ok(productService.getById(id));
    }

    // ---------- Admin: Product (design) ----------

    @Operation(summary = "Admin: list all products", description = "Includes DRAFT/INACTIVE products, unlike the public listing.")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/api/admin/products")
    public ResponseEntity<Page<ProductResponse>> adminList(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(productService.searchAdmin(keyword, pageable));
    }

    @Operation(summary = "Admin: create a product (design)",
            description = "Optionally include an initial `variants` array to create color/size combinations in the same call.")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/api/admin/products")
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        return ResponseEntity.ok(productService.create(request));
    }

    @Operation(summary = "Admin: update product details", description = "Does not touch variants - use the variant endpoints below for those.")
    @SecurityRequirement(name = "bearerAuth")
    @PutMapping("/api/admin/products/{id}")
    public ResponseEntity<ProductResponse> update(@PathVariable Long id,
                                                   @Valid @RequestBody ProductRequest request) {
        return ResponseEntity.ok(productService.update(id, request));
    }

    @Operation(summary = "Admin: delete a product", description = "Cascades to its variants and images (also deletes image files from disk).")
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/api/admin/products/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        productService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ---------- Admin: Variants (color + size) ----------

    @Operation(summary = "Admin: add a color/size variant to a product",
            description = "Each variant needs a unique SKU. This is what actually carries stock.")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/api/admin/products/{id}/variants")
    public ResponseEntity<ProductResponse> addVariant(@PathVariable Long id,
                                                       @Valid @RequestBody ProductVariantRequest request) {
        return ResponseEntity.ok(productService.addVariant(id, request));
    }

    @Operation(summary = "Admin: update a variant's color/size/SKU/price",
            description = "Quantity is NOT editable here - use the stock endpoint so every change is audited.")
    @SecurityRequirement(name = "bearerAuth")
    @PutMapping("/api/admin/products/{id}/variants/{variantId}")
    public ResponseEntity<ProductResponse> updateVariant(@PathVariable Long id,
                                                          @PathVariable Long variantId,
                                                          @Valid @RequestBody ProductVariantRequest request) {
        return ResponseEntity.ok(productService.updateVariant(id, variantId, request));
    }

    @Operation(summary = "Admin: delete a variant")
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/api/admin/products/{id}/variants/{variantId}")
    public ResponseEntity<Void> deleteVariant(@PathVariable Long id, @PathVariable Long variantId) {
        productService.deleteVariant(id, variantId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Admin: adjust a variant's stock", description = "Use reason RESTOCK, ADJUSTMENT, or RETURN. changeQty can be negative.")
    @SecurityRequirement(name = "bearerAuth")
    @PatchMapping("/api/admin/products/{id}/variants/{variantId}/stock")
    public ResponseEntity<ProductResponse> adjustStock(@PathVariable Long id,
                                                        @PathVariable Long variantId,
                                                        @Valid @RequestBody StockAdjustRequest request) {
        return ResponseEntity.ok(productService.adjustStock(id, variantId, request));
    }

    // ---------- Admin: Images ----------

    @Operation(summary = "Admin: upload a product/variant image",
            description = "multipart/form-data with field name `file`. Pass `variantId` to attach a color-specific "
                    + "photo, or omit it for a general product image. First image uploaded becomes primary automatically.")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping(value = "/api/admin/products/{id}/images", consumes = "multipart/form-data")
    public ResponseEntity<ProductResponse> uploadImage(
            @PathVariable Long id,
            @Parameter(description = "Image file (jpg/jpeg/png/webp, max 5MB)")
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) Long variantId,
            @RequestParam(defaultValue = "false") boolean setPrimary) {

        return ResponseEntity.ok(productService.addImage(id, variantId, file, setPrimary));
    }

    @Operation(summary = "Admin: delete a product image")
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/api/admin/products/{id}/images/{imageId}")
    public ResponseEntity<Void> deleteImage(@PathVariable Long id, @PathVariable Long imageId) {
        productService.deleteImage(id, imageId);
        return ResponseEntity.noContent().build();
    }
}
