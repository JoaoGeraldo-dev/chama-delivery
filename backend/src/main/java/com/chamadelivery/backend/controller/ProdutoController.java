package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.dto.ProdutoRequestDTO;
import com.chamadelivery.backend.model.Produto;
import com.chamadelivery.backend.service.ProdutoService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/produtos")
public class ProdutoController {

    private final ProdutoService produtoService;

    public ProdutoController(ProdutoService produtoService){
        this.produtoService = produtoService;
    }

    @PostMapping
    public Produto salvar(@RequestBody ProdutoRequestDTO dto){
        return produtoService.salvar(dto);
    }

    @GetMapping
    public List<Produto> listarTodos(){
        return produtoService.listarTodos();
    }

    @GetMapping("/{id}")
    public Produto buscarPorId(@PathVariable Long id){
        return produtoService.buscarPorId(id);
    }

    @PutMapping("/{id}")
    public Produto atualizar(@PathVariable Long id, @RequestBody ProdutoRequestDTO dto){
        return produtoService.atualizar(id, dto);
    }

    @PatchMapping("/{id}/desativar")
    public Produto desativer(@PathVariable Long id){
        return produtoService.desativar(id);
    }

    @PatchMapping("/{id}/estoque/adicionar")
      public Produto adicionarEstoque(@PathVariable Long id, @RequestParam Integer quantidade){
        return produtoService.adicionarEstoque(id, quantidade);
    }

    @PatchMapping("/{id}/estoque/remover")
    public Produto removerEstoque(@PathVariable Long id, @RequestParam Integer quantidade){
        return produtoService.removerEstoque(id, quantidade);
    }



}
