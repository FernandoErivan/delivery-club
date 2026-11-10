package com.clubedelivery.service;

import com.clubedelivery.exception.InvalidRequestException;
import org.springframework.data.domain.Pageable;

import java.util.Set;
import java.util.stream.Collectors;

// Aceita ordenacao apenas por campos conhecidos (evita erro 500 e ordenacao por campos internos).
final class SortValidator {

    private SortValidator() {
    }

    static void validate(Pageable pageable, Set<String> allowedFields) {
        pageable.getSort().forEach(order -> {
            if (!allowedFields.contains(order.getProperty())) {
                throw new InvalidRequestException("Campo de ordenação inválido: '" + order.getProperty()
                        + "'. Use um destes: "
                        + allowedFields.stream().sorted().collect(Collectors.joining(", ")));
            }
        });
    }
}
