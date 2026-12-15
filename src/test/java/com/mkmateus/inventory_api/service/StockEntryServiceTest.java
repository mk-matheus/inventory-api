package com.mkmateus.inventory_api.service;

import com.mkmateus.inventory_api.dto.request.StockEntryRequest;
import com.mkmateus.inventory_api.entity.Product;
import com.mkmateus.inventory_api.entity.StockEntry;
import com.mkmateus.inventory_api.exception.InsufficientStockException;
import com.mkmateus.inventory_api.repository.StockEntryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StockEntryServiceTest {

    @Mock
    StockEntryRepository stockEntryRepository;
    @Mock
    ProductService productService;
    @InjectMocks
    StockEntryService service;

    @Test
    void entradaIncrementaEstoque() {
        UUID id = UUID.randomUUID();
        Product product = Product.builder().name("Produto").quantity(5).build();
        when(productService.findEntityByIdForUpdate(id)).thenReturn(product);
        when(stockEntryRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.register(id, new StockEntryRequest(StockEntry.Type.IN, 3, "Compra"));

        verify(productService).updateQuantity(product, 8);
    }

    @Test
    void saidaValidaDecrementaEstoque() {
        UUID id = UUID.randomUUID();
        Product product = Product.builder().name("Produto").quantity(5).build();
        when(productService.findEntityByIdForUpdate(id)).thenReturn(product);
        when(stockEntryRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.register(id, new StockEntryRequest(StockEntry.Type.OUT, 3, "Venda"));

        verify(productService).updateQuantity(product, 2);
    }

    @Test
    void saidaExcedeEstoqueLanca409() {
        UUID id = UUID.randomUUID();
        Product product = Product.builder().name("Produto").quantity(2).build();
        when(productService.findEntityByIdForUpdate(id)).thenReturn(product);

        assertThrows(InsufficientStockException.class,
                () -> service.register(id,
                        new StockEntryRequest(StockEntry.Type.OUT, 3, "Venda")));
        verifyNoInteractions(stockEntryRepository);
    }
}
