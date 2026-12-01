package com.inventory.service.impl;

import com.inventory.dto.category.CategoryRequest;
import com.inventory.dto.category.CategoryResponse;
import com.inventory.dto.common.PagedResponse;
import com.inventory.entity.Category;
import com.inventory.exception.DuplicateResourceException;
import com.inventory.exception.InvalidOperationException;
import com.inventory.exception.ResourceNotFoundException;
import com.inventory.mapper.DtoMapper;
import com.inventory.repository.CategoryRepository;
import com.inventory.repository.ProductRepository;
import com.inventory.repository.spec.CategorySpecification;
import com.inventory.service.CategoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    @Override
    @Transactional
    public CategoryResponse createCategory(CategoryRequest request) {
        String normalizedName = request.getName().trim();
        if (categoryRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new DuplicateResourceException("Category already exists with name: " + normalizedName);
        }

        Category category = Category.builder()
                .name(normalizedName)
                .description(request.getDescription())
                .active(request.getActive() != null ? request.getActive() : true)
                .build();

        Category saved = categoryRepository.save(category);
        log.info("Created category id={}, name={}", saved.getId(), saved.getName());
        return DtoMapper.toCategoryResponse(saved);
    }

    @Override
    @Transactional
    public CategoryResponse updateCategory(Long id, CategoryRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category", id));

        String normalizedName = request.getName().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(normalizedName, id)) {
            throw new DuplicateResourceException("Category already exists with name: " + normalizedName);
        }

        category.setName(normalizedName);
        category.setDescription(request.getDescription());
        if (request.getActive() != null) {
            category.setActive(request.getActive());
        }

        Category updated = categoryRepository.save(category);
        log.info("Updated category id={}, name={}", updated.getId(), updated.getName());
        return DtoMapper.toCategoryResponse(updated);
    }

    @Override
    public CategoryResponse getCategoryById(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category", id));
        return DtoMapper.toCategoryResponse(category);
    }

    @Override
    public PagedResponse<CategoryResponse> getCategories(String keyword, Boolean active, Pageable pageable) {
        Page<CategoryResponse> page = categoryRepository
                .findAll(CategorySpecification.withFilters(keyword, active), pageable)
                .map(DtoMapper::toCategoryResponse);
        return PagedResponse.from(page);
    }

    @Override
    @Transactional
    public void deleteCategory(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category", id));

        if (productRepository.existsByCategoryId(id)) {
            throw new InvalidOperationException(
                    "Cannot delete category '" + category.getName() + "' because it has associated products");
        }

        categoryRepository.delete(category);
        log.info("Deleted category id={}, name={}", id, category.getName());
    }
}
