package com.clubedelivery.config;

import com.clubedelivery.dto.EstablishmentRequest;
import com.clubedelivery.dto.EstablishmentResponse;
import com.clubedelivery.dto.PromotionRequest;
import com.clubedelivery.model.EstablishmentCategory;
import com.clubedelivery.model.Role;
import com.clubedelivery.repository.EstablishmentRepository;
import com.clubedelivery.service.EstablishmentService;
import com.clubedelivery.service.PromotionService;
import com.clubedelivery.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DemoDataInitializerTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-10T12:00:00Z"), ZoneOffset.UTC);
    private static final String DEMO_EMAIL = "demo@clubedelivery.com";

    @Mock
    private EstablishmentRepository establishmentRepository;

    @Mock
    private EstablishmentService establishmentService;

    @Mock
    private PromotionService promotionService;

    @Mock
    private UserService userService;

    private DemoDataInitializer initializer(boolean enabled, String userPassword) {
        return new DemoDataInitializer(establishmentRepository, establishmentService, promotionService,
                userService, CLOCK, enabled, DEMO_EMAIL, userPassword);
    }

    @Test
    void shouldDoNothingWhenDisabled() {
        initializer(false, "Demo12345").run();

        verifyNoInteractions(establishmentRepository, establishmentService, promotionService, userService);
    }

    @Test
    void shouldCreateEstablishmentsAndPromotionsWhenTheyDoNotExist() {
        when(establishmentRepository.existsByNameIgnoreCase(anyString())).thenReturn(false);
        when(establishmentService.create(any(EstablishmentRequest.class)))
                .thenReturn(new EstablishmentResponse(1L, "x", "d", "c", null));

        initializer(true, "").run();

        verify(establishmentService, times(6)).create(any(EstablishmentRequest.class));
        verify(promotionService, times(8)).create(any(PromotionRequest.class));
        verify(userService, never()).create(anyString(), anyString(), any(), anyString(), any(Role.class));
    }

    @Test
    void demoEstablishmentsShouldOnlyUseOfficialCategories() {
        when(establishmentRepository.existsByNameIgnoreCase(anyString())).thenReturn(false);
        when(establishmentService.create(any(EstablishmentRequest.class)))
                .thenReturn(new EstablishmentResponse(1L, "x", "d", "c", null));

        initializer(true, "").run();

        ArgumentCaptor<EstablishmentRequest> captor = ArgumentCaptor.forClass(EstablishmentRequest.class);
        verify(establishmentService, times(6)).create(captor.capture());
        // O EstablishmentService recusa categorias fora da lista; aqui garantimos que a demo não depende disso.
        assertThat(captor.getAllValues())
                .extracting(EstablishmentRequest::category)
                .allSatisfy(category -> assertThat(EstablishmentCategory.labels()).contains(category));
    }

    @Test
    void shouldNotDuplicateExistingEstablishments() {
        when(establishmentRepository.existsByNameIgnoreCase(anyString())).thenReturn(true);

        initializer(true, "").run();

        verify(establishmentService, never()).create(any(EstablishmentRequest.class));
        verify(promotionService, never()).create(any(PromotionRequest.class));
    }

    @Test
    void shouldCreateDemoUserOnlyWhenPasswordIsConfiguredAndUserIsMissing() {
        when(establishmentRepository.existsByNameIgnoreCase(anyString())).thenReturn(true);
        when(userService.existsByEmail(DEMO_EMAIL)).thenReturn(false);

        initializer(true, "Demo12345").run();

        verify(userService).create("Usuário Demo", DEMO_EMAIL, "81999990000", "Demo12345", Role.USER);
    }

    @Test
    void shouldNotRecreateDemoUserThatAlreadyExists() {
        when(establishmentRepository.existsByNameIgnoreCase(anyString())).thenReturn(true);
        when(userService.existsByEmail(DEMO_EMAIL)).thenReturn(true);

        initializer(true, "Demo12345").run();

        verify(userService, never()).create(anyString(), anyString(), any(), anyString(), any(Role.class));
    }
}
