package com.inventory.service;

import com.inventory.dto.category.CategoryRequest;
import com.inventory.dto.category.CategoryResponse;
import com.inventory.dto.common.PagedResponse;
import org.springframework.data.domain.Pageable;

public interface CategoryService {

    CategoryResponse createCategory(CategoryRequest request);

    CategoryResponse updateCategory(Long id, CategoryRequest request);

    CategoryResponse getCategoryById(Long id);

    PagedResponse<CategoryResponse> getCategories(String keyword, Boolean active, Pageable pageable);

    void deleteCategory(Long id);
}
