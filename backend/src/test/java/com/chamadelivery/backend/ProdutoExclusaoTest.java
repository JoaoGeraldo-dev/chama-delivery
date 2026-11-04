package com.chamadelivery.backend;

import com.chamadelivery.backend.model.Produto;
import com.chamadelivery.backend.repository.CategoriaRepository;
import com.chamadelivery.backend.repository.ItemPedidoRepository;
import com.chamadelivery.backend.repository.ProdutoRepository;
import com.chamadelivery.backend.service.ProdutoService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProdutoExclusaoTest {
    @Test void nuncaExcluiProdutoComPedido() {
        ProdutoRepository produtos=mock(ProdutoRepository.class);
        ItemPedidoRepository itens=mock(ItemPedidoRepository.class);
        Produto p=new Produto();p.setId(7L);
        when(produtos.findByIdForUpdate(7L)).thenReturn(Optional.of(p));
        when(itens.existsByProdutoId(7L)).thenReturn(true);
        ProdutoService service=new ProdutoService(produtos,mock(CategoriaRepository.class),itens);
        ResponseStatusException erro=assertThrows(ResponseStatusException.class,()->service.excluirSemHistorico(7L));
        assertEquals(HttpStatus.CONFLICT,erro.getStatusCode());
        verify(produtos,never()).delete(any());
    }
    @Test void permiteExcluirSomenteSemHistorico() {
        ProdutoRepository produtos=mock(ProdutoRepository.class);
        ItemPedidoRepository itens=mock(ItemPedidoRepository.class);
        Produto p=new Produto();p.setId(9L);
        when(produtos.findByIdForUpdate(9L)).thenReturn(Optional.of(p));
        ProdutoService service=new ProdutoService(produtos,mock(CategoriaRepository.class),itens);
        service.excluirSemHistorico(9L);
        verify(itens).existsByProdutoId(9L);
        verify(produtos).delete(p);
        verify(produtos).flush();
    }
}
