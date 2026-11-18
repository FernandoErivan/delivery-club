package com.clubedelivery.service;

import com.clubedelivery.model.RevokedToken;
import com.clubedelivery.repository.RevokedTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;


// Logout de verdade em uma API stateless: o token (identificado pelo "jti") entra em uma lista de revogados
// e passa a ser recusado mesmo antes de expirar.
// Propositalmente SEM @Transactional no metodo: cada operação do repositorio tem a propria transação,
// assim um registro duplicado (dois logouts simultaneos) pode ser ignorado sem marcar a transação como "so rollback".

@Service
@RequiredArgsConstructor
public class TokenRevocationService {

    private final RevokedTokenRepository repository;
    private final Clock clock;

    public void revoke(String jti, Instant expiresAt) {
        Instant now = Instant.now(clock);

        // Mantem a tabela pequena: tokens que ja expiraram sozinhos nao precisam ficar na lista
        repository.deleteExpired(now);

        // Tokens emitidos antes desta funcionalidade nao tem "jti": nao ha o que revogar no servidor
        if (jti == null || jti.isBlank() || expiresAt == null) {
            return;
        }
        if (repository.existsById(jti)) {
            return;
        }
        try {
            repository.save(new RevokedToken(jti, expiresAt, now));
        } catch (DataIntegrityViolationException alreadyRevoked) {
            // outro logout do mesmo token chegou ao mesmo tempo: o resultado desejado ja foi alcancado
        }
    }
}
