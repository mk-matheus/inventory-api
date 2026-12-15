package com.mkmateus.inventory_api.service;

import com.mkmateus.inventory_api.dto.request.CreateCategoryRequest;
import com.mkmateus.inventory_api.dto.request.UpdateCategoryRequest;
import com.mkmateus.inventory_api.entity.Category;
import com.mkmateus.inventory_api.exception.CategoryNotFoundException;
import com.mkmateus.inventory_api.exception.DuplicateResourceException;
import com.mkmateus.inventory_api.repository.CategoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {
    @Mock
    CategoryRepository repository;
    @InjectMocks
    CategoryService service;

    @Test
    void rejeitaNomeDuplicadoSemDiferenciarMaiusculas() {
        when(repository.existsByNameIgnoreCase("bebidas")).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> service.create(new CreateCategoryRequest("bebidas", null)));
        verify(repository, never()).save(any(Category.class));
    }

    @Test
    void criaCategoriaEListaCategorias() {
        when(repository.existsByNameIgnoreCase("Bebidas")).thenReturn(false);
        when(repository.save(any(Category.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(repository.findAllByOrderByNameAsc())
                .thenReturn(List.of(Category.builder().name("Bebidas").description("desc").build()));

        assertEquals("Bebidas", service.create(
                new CreateCategoryRequest("Bebidas", "desc")).name());
        assertEquals(1, service.findAll().size());
    }

    @Test
    void buscaAtualizaERemoveCategoria() {
        UUID id = UUID.randomUUID();
        Category category = Category.builder().name("Mercearia").description("old").build();
        when(repository.findById(id)).thenReturn(Optional.of(category));
        when(repository.findByNameIgnoreCase("Mercearia atualizada"))
                .thenReturn(Optional.empty());
        when(repository.save(category)).thenReturn(category);
        when(repository.existsById(id)).thenReturn(true);

        assertEquals("Mercearia", service.findById(id).name());
        assertEquals("Mercearia atualizada",
                service.update(id, new UpdateCategoryRequest("Mercearia atualizada", "new")).name());
        service.delete(id);

        verify(repository).deleteById(id);
    }

    @Test
    void rejeitaCategoriaInexistenteEAtualizacaoComNomeDuplicado() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        assertThrows(CategoryNotFoundException.class, () -> service.findById(id));
        assertThrows(CategoryNotFoundException.class, () ->
                service.update(id, new UpdateCategoryRequest("duplicada", null)));
        assertThrows(CategoryNotFoundException.class, () -> service.findEntityById(id));

        Category existing = Category.builder().name("existing").build();
        Category target = Category.builder().name("target").build();
        ReflectionTestUtils.setField(existing, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(target, "id", id);
        when(repository.findById(id)).thenReturn(Optional.of(target));
        when(repository.findByNameIgnoreCase("existing")).thenReturn(Optional.of(existing));
        assertThrows(DuplicateResourceException.class, () ->
                service.update(id, new UpdateCategoryRequest("existing", null)));

        when(repository.existsById(id)).thenReturn(false);
        assertThrows(CategoryNotFoundException.class, () -> service.delete(id));
    }
}
