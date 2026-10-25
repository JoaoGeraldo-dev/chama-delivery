package com.chamadelivery.backend.service;

import com.chamadelivery.backend.model.Categoria;
import com.chamadelivery.backend.repository.CategoriaRepository;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;

    public CategoriaService(CategoriaRepository categoriaRepository){
        this.categoriaRepository = categoriaRepository;
    }

    public Categoria salvar(Categoria categoria){
        if (categoria == null || categoria.getNome() == null || categoria.getNome().isBlank() || categoria.getNome().length() > 80)
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Nome de categoria inválido");
        categoria.setId(null);
        categoria.setNome(categoria.getNome().trim());
        return categoriaRepository.save(categoria);
    }

    public List<Categoria> listarTodas(){
        return categoriaRepository.findAll();
    }


}
