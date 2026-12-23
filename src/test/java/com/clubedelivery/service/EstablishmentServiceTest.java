package com.clubedelivery.service;

import com.clubedelivery.dto.EstablishmentRequest;
import com.clubedelivery.dto.EstablishmentResponse;
import com.clubedelivery.exception.ConflictException;
import com.clubedelivery.exception.InvalidRequestException;
import com.clubedelivery.exception.ResourceNotFoundException;
import com.clubedelivery.model.Establishment;
import com.clubedelivery.repository.EstablishmentRepository;
import com.clubedelivery.repository.PromotionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EstablishmentServiceTest {

    @Mock
    private EstablishmentRepository repository;

    @Mock
    private PromotionRepository promotionRepository;

    @InjectMocks
    private EstablishmentService service;

    private static Establishment existing(Long id) {
        Establishment e = new Establishment();
        e.setId(id);
        e.setName("Pizzaria Antiga");
        e.setCategory("Pizzaria");
        return e;
    }

    @Test
    void createShouldTrimAndPersistWithTheOfficialCategorySpelling() {
        when(repository.save(any(Establishment.class))).thenAnswer(inv -> {
            Establishment e = inv.getArgument(0);
            e.setId(1L);
            return e;
        });

        EstablishmentResponse response = service.create(
                new EstablishmentRequest("  Burger House ", "Artesanal", " hambúrguer ", null));

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("Burger House");
        assertThat(response.category()).isEqualTo("Hambúrguer");
    }

    @Test
    void createShouldRejectCategoryOutsideTheOfficialList() {
        assertThatThrownBy(() -> service.create(
                new EstablishmentRequest("Burger House", null, "Hamburguer", null)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("Categoria inválida")
                .hasMessageContaining("Hambúrguer"); // a mensagem lista as categorias aceitas

        verify(repository, never()).save(any(Establishment.class));
    }

    @Test
    void updateShouldRejectCategoryOutsideTheOfficialListWithoutChangingAnything() {
        Establishment e = existing(5L);
        when(repository.findById(5L)).thenReturn(Optional.of(e));

        assertThatThrownBy(() -> service.update(5L,
                new EstablishmentRequest("Outro Nome", "Outra descrição", "Pizza", null)))
                .isInstanceOf(InvalidRequestException.class);

        assertThat(e.getName()).isEqualTo("Pizzaria Antiga");
        assertThat(e.getDescription()).isNull();
        assertThat(e.getCategory()).isEqualTo("Pizzaria");
    }

    @Test
    void findByIdShouldThrowWhenMissing() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void updateShouldChangeFields() {
        Establishment e = existing(5L);
        when(repository.findById(5L)).thenReturn(Optional.of(e));

        EstablishmentResponse response = service.update(5L,
                new EstablishmentRequest("Nova Pizzaria", "Forno a lenha", "Pizzaria", "http://img/x.png"));

        assertThat(response.name()).isEqualTo("Nova Pizzaria");
        assertThat(e.getImageUrl()).isEqualTo("http://img/x.png");
    }

    @Test
    void deleteShouldRemoveExisting() {
        Establishment e = existing(7L);
        when(repository.findById(7L)).thenReturn(Optional.of(e));

        service.delete(7L);

        verify(repository).delete(e);
    }

    @Test
    void deleteShouldNotCallRepositoryDeleteWhenMissing() {
        when(repository.findById(8L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(8L)).isInstanceOf(ResourceNotFoundException.class);
        verify(repository, never()).delete(any(Establishment.class));
    }

    @Test
    void findAllShouldRejectUnknownSortField() {
        assertThatThrownBy(() -> service.findAll(null, null, PageRequest.of(0, 10, Sort.by("string"))))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("string");
    }

    @Test
    void deleteShouldBeBlockedWhenEstablishmentHasPromotions() {
        Establishment e = existing(9L);
        when(repository.findById(9L)).thenReturn(Optional.of(e));
        when(promotionRepository.existsByEstablishmentId(9L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(9L)).isInstanceOf(ConflictException.class);
        verify(repository, never()).delete(any(Establishment.class));
    }
}
