package com.bd.threadora.controller;


import com.bd.threadora.dto.category.CategoryRequest;
import com.bd.threadora.dto.category.CategoryResponse;
import com.bd.threadora.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Categories", description = "Storefront browsing (public) and admin category management")
public class CategoryController {

    private final CategoryService categoryService;

    // ---------- Public (storefront) ----------

    @Operation(summary = "Get top-level active categories")
    @SecurityRequirements
    @GetMapping("/api/categories")
    public ResponseEntity<List<CategoryResponse>> getTopLevelCategories() {
        return ResponseEntity.ok(categoryService.getTopLevel());
    }

    @Operation(summary = "Get active subcategories of a parent category")
    @SecurityRequirements
    @GetMapping("/api/categories/{parentId}/subcategories")
    public ResponseEntity<List<CategoryResponse>> getSubcategories(@PathVariable Long parentId) {
        return ResponseEntity.ok(categoryService.getSubcategories(parentId));
    }

    // ---------- Admin ----------

    @Operation(summary = "Admin: list all categories", description = "Includes inactive ones, unlike the public endpoints.")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/api/admin/categories")
    public ResponseEntity<List<CategoryResponse>> getAll() {
        return ResponseEntity.ok(categoryService.getAll());
    }

    @Operation(summary = "Admin: create a category")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/api/admin/categories")
    public ResponseEntity<CategoryResponse> create(@Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.ok(categoryService.create(request));
    }

    @Operation(summary = "Admin: update a category")
    @SecurityRequirement(name = "bearerAuth")
    @PutMapping("/api/admin/categories/{id}")
    public ResponseEntity<CategoryResponse> update(@PathVariable Long id,
                                                    @Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.ok(categoryService.update(id, request));
    }

    @Operation(summary = "Admin: delete a category")
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/api/admin/categories/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
