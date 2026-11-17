package com.clubedelivery.repository;

import com.clubedelivery.model.Establishment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface EstablishmentRepository
        extends JpaRepository<Establishment, Long>, JpaSpecificationExecutor<Establishment> {

    boolean existsByNameIgnoreCase(String name);
}
