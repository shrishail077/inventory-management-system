package com.inventory.service.impl;

import com.inventory.dto.common.PagedResponse;
import com.inventory.dto.supplier.SupplierRequest;
import com.inventory.dto.supplier.SupplierResponse;
import com.inventory.entity.Supplier;
import com.inventory.exception.DuplicateResourceException;
import com.inventory.exception.InvalidOperationException;
import com.inventory.exception.ResourceNotFoundException;
import com.inventory.mapper.DtoMapper;
import com.inventory.repository.ProductRepository;
import com.inventory.repository.PurchaseOrderRepository;
import com.inventory.repository.SupplierRepository;
import com.inventory.repository.spec.SupplierSpecification;
import com.inventory.service.SupplierService;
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
public class SupplierServiceImpl implements SupplierService {

    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;

    @Override
    @Transactional
    public SupplierResponse createSupplier(SupplierRequest request) {
        String normalizedCode = request.getCode().trim().toUpperCase();
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        if (supplierRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new DuplicateResourceException("Supplier already exists with code: " + normalizedCode);
        }
        if (supplierRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("Supplier already exists with email: " + normalizedEmail);
        }

        Supplier supplier = Supplier.builder()
                .code(normalizedCode)
                .name(request.getName().trim())
                .contactPerson(request.getContactPerson())
                .email(normalizedEmail)
                .phone(request.getPhone())
                .address(request.getAddress())
                .active(request.getActive() != null ? request.getActive() : true)
                .build();

        Supplier saved = supplierRepository.save(supplier);
        log.info("Created supplier id={}, code={}", saved.getId(), saved.getCode());
        return DtoMapper.toSupplierResponse(saved);
    }

    @Override
    @Transactional
    public SupplierResponse updateSupplier(Long id, SupplierRequest request) {
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier", id));

        String normalizedCode = request.getCode().trim().toUpperCase();
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        if (supplierRepository.existsByCodeIgnoreCaseAndIdNot(normalizedCode, id)) {
            throw new DuplicateResourceException("Supplier already exists with code: " + normalizedCode);
        }
        if (supplierRepository.existsByEmailIgnoreCaseAndIdNot(normalizedEmail, id)) {
            throw new DuplicateResourceException("Supplier already exists with email: " + normalizedEmail);
        }

        supplier.setCode(normalizedCode);
        supplier.setName(request.getName().trim());
        supplier.setContactPerson(request.getContactPerson());
        supplier.setEmail(normalizedEmail);
        supplier.setPhone(request.getPhone());
        supplier.setAddress(request.getAddress());
        if (request.getActive() != null) {
            supplier.setActive(request.getActive());
        }

        Supplier updated = supplierRepository.save(supplier);
        log.info("Updated supplier id={}, code={}", updated.getId(), updated.getCode());
        return DtoMapper.toSupplierResponse(updated);
    }

    @Override
    public SupplierResponse getSupplierById(Long id) {
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier", id));
        return DtoMapper.toSupplierResponse(supplier);
    }

    @Override
    public PagedResponse<SupplierResponse> getSuppliers(String keyword, Boolean active, Pageable pageable) {
        Page<SupplierResponse> page = supplierRepository
                .findAll(SupplierSpecification.withFilters(keyword, active), pageable)
                .map(DtoMapper::toSupplierResponse);
        return PagedResponse.from(page);
    }

    @Override
    @Transactional
    public void deleteSupplier(Long id) {
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier", id));

        if (productRepository.existsBySupplierId(id) || purchaseOrderRepository.existsBySupplierId(id)) {
            throw new InvalidOperationException(
                    "Cannot delete supplier '" + supplier.getName() + "' because it is referenced by products or purchase orders");
        }

        supplierRepository.delete(supplier);
        log.info("Deleted supplier id={}, code={}", id, supplier.getCode());
    }
}
