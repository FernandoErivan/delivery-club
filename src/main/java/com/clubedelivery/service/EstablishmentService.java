package com.clubedelivery.service;

import com.clubedelivery.model.Establishment;
import com.clubedelivery.repository.EstablishmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EstablishmentService {

    @Autowired
    private EstablishmentRepository repository;

    public List<Establishment> listar(){
        return repository.findAll();
    }

    public Establishment cadastrar(Establishment establishment){
        return repository.save(establishment);
    }
}
