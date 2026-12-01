package com.inventory.service;

import com.inventory.dto.common.PagedResponse;
import com.inventory.dto.supplier.SupplierRequest;
import com.inventory.dto.supplier.SupplierResponse;
import org.springframework.data.domain.Pageable;

public interface SupplierService {

    SupplierResponse createSupplier(SupplierRequest request);

    SupplierResponse updateSupplier(Long id, SupplierRequest request);

    SupplierResponse getSupplierById(Long id);

    PagedResponse<SupplierResponse> getSuppliers(String keyword, Boolean active, Pageable pageable);

    void deleteSupplier(Long id);
}
