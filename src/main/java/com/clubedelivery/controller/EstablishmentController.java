package com.clubedelivery.controller;

import com.clubedelivery.dto.EstablishmentRequest;
import com.clubedelivery.dto.EstablishmentResponse;
import com.clubedelivery.service.EstablishmentService;
import com.clubedelivery.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/establishments")
@RequiredArgsConstructor
@Tag(name = "Establishments", description = "Estabelecimentos parceiros")
public class EstablishmentController {

    private final EstablishmentService service;

    @GetMapping
    @Operation(summary = "Lista estabelecimentos (paginado, com filtros opcionais)")
    public Page<EstablishmentResponse> list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String name,
            @ParameterObject @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return service.findAll(category, name, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalha um estabelecimento")
    public EstablishmentResponse get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    @Operation(summary = "Cadastra um estabelecimento (admin)",
               security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
    public ResponseEntity<EstablishmentResponse> create(@Valid @RequestBody EstablishmentRequest request) {
        EstablishmentResponse created = service.create(request);
        return ResponseEntity
                .created(URI.create("/api/establishments/" + created.id()))
                .body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Atualiza um estabelecimento (admin)",
               security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
    public EstablishmentResponse update(@PathVariable Long id,
                                        @Valid @RequestBody EstablishmentRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove um estabelecimento (admin)",
               security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
