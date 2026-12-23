package com.clubedelivery.service;

import com.clubedelivery.dto.EstablishmentRequest;
import com.clubedelivery.dto.EstablishmentResponse;
import com.clubedelivery.exception.ConflictException;
import com.clubedelivery.exception.InvalidRequestException;
import com.clubedelivery.exception.ResourceNotFoundException;
import com.clubedelivery.model.Establishment;
import com.clubedelivery.model.EstablishmentCategory;
import com.clubedelivery.repository.EstablishmentRepository;
import com.clubedelivery.repository.PromotionRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class EstablishmentService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("id", "name", "category", "createdAt");

    private final EstablishmentRepository repository;
    private final PromotionRepository promotionRepository;

    @Transactional(readOnly = true)
    public Page<EstablishmentResponse> findAll(String category, String name, Pageable pageable) {
        SortValidator.validate(pageable, SORTABLE_FIELDS);
        return repository.findAll(filter(category, name), pageable)
                .map(EstablishmentResponse::from);
    }

    @Transactional(readOnly = true)
    public EstablishmentResponse findById(Long id) {
        return EstablishmentResponse.from(getOrThrow(id));
    }

    @Transactional
    public EstablishmentResponse create(EstablishmentRequest request) {
        Establishment establishment = new Establishment();
        apply(establishment, request);
        return EstablishmentResponse.from(repository.save(establishment));
    }

    @Transactional
    public EstablishmentResponse update(Long id, EstablishmentRequest request) {
        Establishment establishment = getOrThrow(id);
        apply(establishment, request);
        return EstablishmentResponse.from(establishment); // entidade gerenciada: flush no commit
    }

    @Transactional
    public void delete(Long id) {
        Establishment establishment = getOrThrow(id);
        if (promotionRepository.existsByEstablishmentId(id)) {
            throw new ConflictException(
                    "O estabelecimento possui promoções vinculadas. Remova as promoções antes de excluí-lo.");
        }
        repository.delete(establishment);
    }

    private Establishment getOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Estabelecimento " + id + " não encontrado"));
    }

    private void apply(Establishment target, EstablishmentRequest source) {
        String category = resolveCategory(source.category()); // valida antes de alterar qualquer campo
        target.setName(source.name().trim());
        target.setDescription(source.description());
        target.setCategory(category);
        target.setImageUrl(source.imageUrl());
    }

    // So categorias da lista oficial. A grafia gravada é sempre a oficial ("  pizzaria " vira "Pizzaria").
    private String resolveCategory(String requested) {
        return EstablishmentCategory.fromLabel(requested)
                .map(EstablishmentCategory::label)
                .orElseThrow(() -> new InvalidRequestException(
                        "Categoria inválida. Categorias aceitas: "
                                + String.join(", ", EstablishmentCategory.labels()) + "."));
    }

    private Specification<Establishment> filter(String category, String name) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (category != null && !category.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("category")), category.trim().toLowerCase()));
            }
            if (name != null && !name.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("name")), "%" + name.trim().toLowerCase() + "%"));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
