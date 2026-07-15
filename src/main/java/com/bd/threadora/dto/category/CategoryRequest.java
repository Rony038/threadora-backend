package com.bd.threadora.dto.category;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CategoryRequest {

    @NotBlank(message = "Category name is required")
    private String name;

    private Long parentId; // null for top-level category

    private String imageUrl;

    private boolean active = true;

    private int sortOrder = 0;
}
