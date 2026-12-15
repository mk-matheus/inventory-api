package com.mkmateus.inventory_api.controller;

import com.mkmateus.inventory_api.dto.request.CreateProductRequest;
import com.mkmateus.inventory_api.dto.request.UpdateProductRequest;
import com.mkmateus.inventory_api.dto.response.ProductResponse;
import com.mkmateus.inventory_api.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@Tag(name = "Produtos")
public class ProductController {

    private final ProductService productService;

    @PostMapping
    @Operation(summary = "Cadastra um produto")
    @ApiResponse(responseCode = "201", description = "Produto criado")
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
        ProductResponse response = productService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    public ResponseEntity<Page<ProductResponse>> findAll(Pageable pageable) {
        return ResponseEntity.ok(productService.findAll(pageable));
    }

    @GetMapping("/search")
    public ResponseEntity<Page<ProductResponse>> search(
            @RequestParam String term, Pageable pageable) {
        return ResponseEntity.ok(productService.search(term, pageable));
    }

    @GetMapping("/category/{id}")
    public ResponseEntity<Page<ProductResponse>> findByCategory(
            @PathVariable UUID id, Pageable pageable) {
        return ResponseEntity.ok(productService.findByCategory(id, pageable));
    }

    @GetMapping("/low-stock")
    @Operation(summary = "Lista produtos com estoque abaixo do limite informado")
    public ResponseEntity<Page<ProductResponse>> findLowStock(
            @RequestParam(defaultValue = "10") int threshold, Pageable pageable) {
        return ResponseEntity.ok(productService.findLowStock(threshold, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> findById(@PathVariable UUID id) {
        return ResponseEntity.ok(productService.findById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductResponse> update(
            @PathVariable UUID id, @Valid @RequestBody UpdateProductRequest request) {
        return ResponseEntity.ok(productService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('TENANT_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        productService.deactivate(id);
        return ResponseEntity.noContent().build();
    }
}
