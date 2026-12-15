package com.mkmateus.inventory_api.service;

import com.mkmateus.inventory_api.dto.request.CreateProductRequest;
import com.mkmateus.inventory_api.dto.request.UpdateProductRequest;
import com.mkmateus.inventory_api.entity.Category;
import com.mkmateus.inventory_api.entity.Product;
import com.mkmateus.inventory_api.exception.ProductNotFoundException;
import com.mkmateus.inventory_api.repository.ProductRepository;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {
    @Mock
    ProductRepository productRepository;
    @Mock
    CategoryService categoryService;
    @InjectMocks
    ProductService service;

    @Test
    void createsActiveProductWithRequestQuantity() {
        when(productRepository.save(any(Product.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.create(new CreateProductRequest(
                "Papel", "descartável", new BigDecimal("12.50"), 4, null));

        assertEquals("Papel", response.name());
        assertEquals(4, response.quantity());
        assertEquals(new BigDecimal("12.50"), response.price());
        assertEquals(true, response.active());
        verifyNoInteractions(categoryService);
    }

    @Test
    void searchesListsAndFiltersLowStock() {
        Product product = product();
        var pageable = PageRequest.of(0, 10);
        when(productRepository.findAllByActiveTrue(pageable))
                .thenReturn(new PageImpl<>(List.of(product)));
        when(productRepository.findAllByActiveTrueAndNameContainingIgnoreCase("paper", pageable))
                .thenReturn(new PageImpl<>(List.of(product)));
        when(productRepository.findAllByActiveTrueAndQuantityLessThanEqual(3, pageable))
                .thenReturn(new PageImpl<>(List.of(product)));

        assertEquals(1, service.findAll(pageable).getTotalElements());
        assertEquals(1, service.search("paper", pageable).getTotalElements());
        assertEquals(1, service.findLowStock(3, pageable).getTotalElements());
    }

    @Test
    void findsByCategoryAndUpdatesProductWithoutChangingQuantity() {
        UUID id = UUID.randomUUID();
        Category category = Category.builder().name("Papelaria").description(null).build();
        Product product = product();
        product.setQuantity(9);
        when(categoryService.findEntityById(id)).thenReturn(category);
        when(productRepository.findAllByActiveTrueAndCategory(category, PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(product)));
        when(productRepository.findByIdAndActiveTrue(id)).thenReturn(Optional.of(product));
        when(productRepository.save(product)).thenReturn(product);

        assertEquals(1, service.findByCategory(id, PageRequest.of(0, 10)).getTotalElements());
        var response = service.update(id, new UpdateProductRequest(
                "Papel novo", "descricao", new BigDecimal("14.00"), id));
        assertEquals("Papel novo", response.name());
        assertEquals(9, response.quantity());
    }

    @Test
    void softDeletesAndLoadsProductsOrThrowsWhenMissing() {
        UUID id = UUID.randomUUID();
        Product product = product();
        when(productRepository.findByIdAndActiveTrue(id)).thenReturn(Optional.of(product));
        when(productRepository.findForUpdateById(id)).thenReturn(Optional.of(product));
        when(productRepository.save(product)).thenReturn(product);

        service.deactivate(id);
        assertEquals(false, product.isActive());
        service.findEntityById(id);
        service.findEntityByIdForUpdate(id);

        when(productRepository.findByIdAndActiveTrue(id)).thenReturn(Optional.empty());
        when(productRepository.findForUpdateById(id)).thenReturn(Optional.empty());
        assertThrows(ProductNotFoundException.class, () -> service.findById(id));
        assertThrows(ProductNotFoundException.class, () -> service.update(id,
                new UpdateProductRequest("missing", null, BigDecimal.ONE, null)));
        assertThrows(ProductNotFoundException.class, () -> service.deactivate(id));
        assertThrows(ProductNotFoundException.class, () -> service.findEntityById(id));
        assertThrows(ProductNotFoundException.class, () -> service.findEntityByIdForUpdate(id));
    }

    private Product product() {
        return Product.builder()
                .name("Papel")
                .description("descartável")
                .price(new BigDecimal("12.50"))
                .quantity(2)
                .active(true)
                .build();
    }
}
