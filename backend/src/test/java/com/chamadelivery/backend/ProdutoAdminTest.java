package com.chamadelivery.backend;

import com.chamadelivery.backend.dto.ProdutoRequestDTO;
import com.chamadelivery.backend.model.Categoria;
import com.chamadelivery.backend.model.Produto;
import com.chamadelivery.backend.repository.CategoriaRepository;
import com.chamadelivery.backend.repository.ProdutoRepository;
import com.chamadelivery.backend.repository.ItemPedidoRepository;
import com.chamadelivery.backend.service.ProdutoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** V09: edição de preço/foto não deve repor estoque consumido por compras. */
class ProdutoAdminTest {
    ProdutoRepository produtos;
    ItemPedidoRepository itens;
    CategoriaRepository categorias;
    ProdutoService service;
    Produto produto;
    ProdutoRequestDTO dto;

    @BeforeEach void configurar(){
        produtos=mock(ProdutoRepository.class);
        categorias=mock(CategoriaRepository.class);
        itens=mock(ItemPedidoRepository.class);
        service=new ProdutoService(produtos,categorias,itens);
        Categoria categoria=new Categoria();categoria.setId(1L);categoria.setNome("Refrigerantes");
        produto=new Produto();produto.setId(4L);produto.setNome("Coca");produto.setCategoria(categoria);
        produto.setPreco(new BigDecimal("6.00"));produto.setEstoque(2);produto.setAtivo(true);
        when(produtos.findByIdForUpdate(4L)).thenReturn(Optional.of(produto));
        when(categorias.findById(1L)).thenReturn(Optional.of(categoria));
        when(produtos.save(any(Produto.class))).thenAnswer(inv->inv.getArgument(0));
        dto=new ProdutoRequestDTO();dto.setNome("Coca 350ml");dto.setCategoriaId(1L);
        dto.setPreco(new BigDecimal("6.99"));dto.setEstoque(999);
        dto.setAlcoolico(false);dto.setAtivo(true);
    }

    @Test void editarPrecoNaoSubstituiEstoque() {
        service.atualizarDetalhes(4L,dto);
        assertEquals(2,produto.getEstoque());
        assertEquals(new BigDecimal("6.99"),produto.getPreco());
    }

    @Test void ajusteNaoPermiteEstoqueNegativo() {
        assertThrows(ResponseStatusException.class,()->service.removerEstoque(4L,3));
        assertEquals(2,produto.getEstoque());
    }

    @Test void estoquePodeSerAcrescidoComTrava() {
        service.adicionarEstoque(4L,2);
        assertEquals(4,produto.getEstoque());
        verify(produtos).findByIdForUpdate(4L);
    }

    @Test void precoNegativoNaoEPermitido() {
        dto.setPreco(new BigDecimal("-1.00"));
        assertThrows(ResponseStatusException.class,()->service.atualizarDetalhes(4L,dto));
    }

    @Test void desativarNaoApagaProduto() {
        service.desativar(4L);
        assertFalse(produto.getAtivo());
        verify(produtos).save(produto);
    }
}
