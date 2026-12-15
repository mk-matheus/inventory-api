package com.mkmateus.inventory_api.controller;

import com.mkmateus.inventory_api.dto.request.StockEntryRequest;
import com.mkmateus.inventory_api.dto.response.StockEntryResponse;
import com.mkmateus.inventory_api.entity.StockEntry;
import com.mkmateus.inventory_api.service.StockEntryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

@RestController
@RequestMapping("/api/products/{productId}/stock")
@RequiredArgsConstructor
@Tag(name = "Estoque")
public class StockEntryController {

    private final StockEntryService stockEntryService;

    @PostMapping
    @Operation(summary = "Registra uma entrada ou saída de estoque")
    @ApiResponse(responseCode = "201", description = "Movimentação registrada")
    @ApiResponse(responseCode = "409", description = "Estoque insuficiente")
    public ResponseEntity<StockEntryResponse> register(
            @PathVariable UUID productId, @Valid @RequestBody StockEntryRequest request) {
        StockEntryResponse response = stockEntryService.register(productId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    @Operation(summary = "Lista movimentações filtradas opcionalmente por tipo")
    public ResponseEntity<Page<StockEntryResponse>> findAll(
            @PathVariable UUID productId,
            @RequestParam(required = false) StockEntry.Type type,
            Pageable pageable) {
        Page<StockEntryResponse> response = type == null
                ? stockEntryService.findByProduct(productId, pageable)
                : stockEntryService.findByProductAndType(productId, type, pageable);
        return ResponseEntity.ok(response);
    }
}
