package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.model.Categoria;
import com.chamadelivery.backend.service.CategoriaService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/categorias")
public class CategoriaController {

    private final CategoriaService categoriaService;

    public CategoriaController(CategoriaService categoriaService){
        this.categoriaService = categoriaService;
    }

    @PostMapping
    public Categoria salvar(@RequestBody Categoria categoria){
        return categoriaService.salvar(categoria);
    }

    @GetMapping
    public List<Categoria> listarTodas(){
        return categoriaService.listarTodas();
    }


}
