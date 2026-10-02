package com.chamadelivery.backend.service;

import com.chamadelivery.backend.dto.ProdutoRequestDTO;
import com.chamadelivery.backend.model.Categoria;
import com.chamadelivery.backend.model.Produto;
import com.chamadelivery.backend.repository.CategoriaRepository;
import com.chamadelivery.backend.repository.ProdutoRepository;
import jakarta.validation.constraints.Null;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ProdutoService{

    private final ProdutoRepository produtoRepository;
    private final CategoriaRepository categoriaRepository;


    public ProdutoService(ProdutoRepository produtoRepository, CategoriaRepository categoriaRepository){
        this.produtoRepository = produtoRepository;
        this.categoriaRepository = categoriaRepository;
    }

    public Produto salvar(ProdutoRequestDTO dto){
        Categoria categoria = categoriaRepository
                .findById(dto.getCategoriaId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Categoria não encontrada"
                        )
                );

        Produto produto = new Produto();

        produto.setNome(dto.getNome());
        produto.setDescricao(dto.getDescricao());
        produto.setPreco(dto.getPreco());
        produto.setEstoque(dto.getEstoque());
        produto.setImagemUrl(dto.getImagemUrl());
        produto.setAtivo(dto.getAtivo());
        produto.setCategoria(categoria);

        return produtoRepository.save(produto);
    }

    public Produto buscarPorId(Long id){
        return produtoRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Produto nao encontrado"
                        )
        );

    }

    public Produto atualizar(Long id, ProdutoRequestDTO dto){
        Produto produto = produtoRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "O produto nao encontrado"
                        )
                );

        Categoria categoria = categoriaRepository.findById(dto.getCategoriaId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Categoria nao foi encontrada"
                        )
                );
        produto.setNome(dto.getNome());
        produto.setDescricao(dto.getDescricao());
        produto.setPreco(dto.getPreco());
        produto.setEstoque(dto.getEstoque());
        produto.setImagemUrl(dto.getImagemUrl());
        produto.setAtivo(dto.getAtivo());
        produto.setCategoria(categoria);

        return produtoRepository.save(produto);
    }

    public Produto desativar(Long id){
        Produto produto = produtoRepository.findById(id)
                .orElseThrow(()->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Produto nao encontrado")
                );
        produto.setAtivo(false);

        return produtoRepository.save(produto);
    }

    public List<Produto> listarTodos(){

        return produtoRepository.findByAtivoTrue();
    }

    public Produto adicionarEstoque(Long id, Integer quantidade){
        Produto produto = produtoRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "produto nao encontrado"
                        )
                );

        if(quantidade == null || quantidade <= 0){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Quantidade deve ser maior que zero"
            );
        }

        produto.setEstoque(produto.getEstoque() + quantidade);
        return produtoRepository.save(produto);
    }

    public Produto removerEstoque(Long id, Integer quantidade){
        Produto produto = produtoRepository.findById(id)
                .orElseThrow(()->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Produto não encontrado"
                        )
                );
        if(quantidade == null || quantidade <= 0){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Quantidade precisa ser maior que 0"
            );
        }

        if(produto.getEstoque() < quantidade){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Estoque insuficiente"
            );
        }

        produto.setEstoque(produto.getEstoque() - quantidade);

        return produtoRepository.save(produto);
    }

}
