package com.clubedelivery.controller;

import com.clubedelivery.model.Establishment;
import com.clubedelivery.service.EstablishmentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/estabelecimentos")
public class EstablishmentController {

    @Autowired
    private EstablishmentService service;

    @GetMapping
    public List<Establishment> listar(){
        return service.listar();
    }

    @PostMapping
    public Establishment cadastrar(
            @RequestBody Establishment establishment){
        return service.cadastrar(establishment);
    }
}
