package com.chamadelivery.backend;

import com.chamadelivery.backend.dto.*;
import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.*;
import com.chamadelivery.backend.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Combo: catálogo, proteção de receita, saída e devolução do estoque físico. */
class ComboServiceTest {
    private Categoria categoria(long id, String nome) {
        Categoria c=new Categoria();c.setId(id);c.setNome(nome);return c;
    }
    private Produto bebida(long id,String nome,int estoque,String custo,boolean alcool) {
        Produto p=new Produto();p.setId(id);p.setNome(nome);p.setAtivo(true);
        p.setCategoria(categoria(10,"Refrigerantes"));p.setEstoque(estoque);
        p.setPreco(new BigDecimal("8.00"));p.setCustoUnitario(new BigDecimal(custo));
        p.setAlcoolico(alcool);return p;
    }
    private Produto combo(long id, Produto a, int qa, Produto b, int qb) {
        Produto c=new Produto();c.setId(id);c.setNome("Kit festa");c.setAtivo(true);
        c.setPreco(new BigDecimal("24.90"));c.setEstoque(0);
        c.setCategoria(categoria(5,"Combos"));c.setAlcoolico(false);c.setCombo(true);
        for (var par: List.of(Map.entry(a,qa),Map.entry(b,qb))) {
            ComboComponente item=new ComboComponente();item.setCombo(c);
            item.setProduto(par.getKey());item.setQuantidade(par.getValue());c.getComboComponentes().add(item);
        }
        return c;
    }
    private ItemPedidoRequestDTO item(long id,int qtd) {
        ItemPedidoRequestDTO req=new ItemPedidoRequestDTO();req.setProdutoId(id);req.setQuantidade(qtd);return req;
    }
    /** Simula o UPDATE condicional do banco: 1 linha quando há estoque, 0 caso contrário. */
    private void simularDebitoCondicional(ProdutoRepository repo, Produto produto) {
        when(repo.debitarEstoqueSeDisponivel(eq(produto.getId()), anyInt())).thenAnswer(inv -> {
            int quantidade = inv.getArgument(1, Integer.class);
            if (quantidade <= 0 || produto.getEstoque() == null || produto.getEstoque() < quantidade)
                return 0;
            produto.setEstoque(produto.getEstoque() - quantidade);
            return 1;
        });
    }
    @Test void estoqueDoComboDependeDasBebidasECustoDoKit() {
        Produto a=bebida(1,"Cola",7,"3.20",false),b=bebida(2,"Agua",9,"1.10",false);
        Produto kit=combo(9,a,2,b,3);
        assertEquals(3,kit.getEstoque());
        assertEquals(0,new BigDecimal("9.70").compareTo(kit.getCustoUnitario()));
        a.setEstoque(1);assertEquals(0,kit.getEstoque());
        a.setEstoque(8);b.setAtivo(false);assertEquals(0,kit.getEstoque());
    }
    @Test void comboComComponenteAlcoolicoSempreRestringeMaioridade() {
        Produto kit=combo(9,bebida(1,"Cerveja",10,"3.00",true),1,
                bebida(2,"Refrigerante",10,"2.00",false),1);
        assertTrue(kit.isRestritoMaioridade());
    }
    @Test void receitaDuplicadaERejeitada() {
        ProdutoRepository repo=mock(ProdutoRepository.class);CategoriaRepository cats=mock(CategoriaRepository.class);
        ProdutoService service=new ProdutoService(repo,cats,mock(ItemPedidoRepository.class));
        Produto a=bebida(1,"Cola",10,"3.00",false);
        when(cats.findById(5L)).thenReturn(Optional.of(categoria(5,"Combos")));
        when(repo.findById(1L)).thenReturn(Optional.of(a));
        ProdutoRequestDTO dto=new ProdutoRequestDTO();dto.setNome("Kit");dto.setPreco(new BigDecimal("12.00"));
        dto.setEstoque(0);dto.setCategoriaId(5L);dto.setAlcoolico(false);
        dto.setComboItens(List.of(new ComboItemRequestDTO(1L,1),new ComboItemRequestDTO(1L,2)));
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,
                ()->service.salvar(dto)).getStatusCode());
        verify(repo,never()).save(any());
    }
    @Test void compraMistaConsomeSemDuplicarEEstornaAoCancelar() {
        Produto a=bebida(1,"Cola",8,"3.00",false),b=bebida(2,"Agua",9,"1.00",false);
        Produto kit=combo(9,a,2,b,1);
        ProdutoRepository repo=mock(ProdutoRepository.class);
        when(repo.findById(1L)).thenReturn(Optional.of(a));
        when(repo.findById(9L)).thenReturn(Optional.of(kit));
        when(repo.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
        when(repo.findByIdForUpdate(2L)).thenReturn(Optional.of(b));
        simularDebitoCondicional(repo, a);
        simularDebitoCondicional(repo, b);
        Usuario u=new Usuario();u.setId(3L);u.setEmail("cliente@example.org");
        u.setRole(Role.CLIENTE);u.setDataNascimento(LocalDate.of(1990,1,1));
        UsuarioRepository usuarios=mock(UsuarioRepository.class);
        when(usuarios.findByEmail(u.getEmail())).thenReturn(Optional.of(u));
        PedidoRepository pedidos=mock(PedidoRepository.class);
        final Pedido[] salvo = {null};
        when(pedidos.saveAndFlush(any(Pedido.class))).thenAnswer(inv->{
            Pedido pp=inv.getArgument(0);pp.setId(55L);salvo[0]=pp;return pp;
        });
        PedidoService service=new PedidoService(pedidos,repo,usuarios,
                mock(EntregaService.class),mock(AsaasSandboxService.class));
        PedidoRequestDTO request=new PedidoRequestDTO();
        request.setItens(List.of(item(9,2),item(1,1))); // 2 kits = 4 colas + 2 aguas, mais 1 cola
        var resposta=service.criar(u.getEmail(),request);
        assertEquals(55L,resposta.getId());
        assertEquals(3,a.getEstoque());assertEquals(7,b.getEstoque());
        // Dois kits (4 Colas + 2 Águas) e uma Cola avulsa: um débito por bebida.
        verify(repo, times(1)).debitarEstoqueSeDisponivel(1L, 5);
        verify(repo, times(1)).debitarEstoqueSeDisponivel(2L, 2);
        assertEquals(0,new BigDecimal("57.80").compareTo(resposta.getTotal()));
        ItemPedido itemCombo=salvo[0].getItens().stream().filter(i->i.getProduto().isCombo()).findFirst().orElseThrow();
        assertEquals(2,itemCombo.getComponentes().size());
        assertEquals(4,itemCombo.getComponentes().get(0).getQuantidade());
        when(pedidos.findByIdForUpdate(55L)).thenReturn(Optional.of(salvo[0]));
        service.atualizarStatus(55L,PedidoStatus.CANCELADO);
        assertEquals(8,a.getEstoque());assertEquals(9,b.getEstoque());
        assertEquals(PedidoStatus.CANCELADO,salvo[0].getStatus());
    }
    @Test void pedidoComKitSemEstoqueNaoAlteraNenhumaBebida() {
        Produto a=bebida(1,"Cola",2,"3.00",false),b=bebida(2,"Agua",9,"1.00",false);
        Produto kit=combo(9,a,2,b,1);
        ProdutoRepository repo=mock(ProdutoRepository.class);
        when(repo.findById(9L)).thenReturn(Optional.of(kit));
        when(repo.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
        when(repo.findByIdForUpdate(2L)).thenReturn(Optional.of(b));
        simularDebitoCondicional(repo, a);
        simularDebitoCondicional(repo, b);
        Usuario u=new Usuario();u.setId(3L);u.setEmail("cliente@example.org");u.setRole(Role.CLIENTE);
        u.setDataNascimento(LocalDate.of(1990,1,1));
        UsuarioRepository usuarios=mock(UsuarioRepository.class);
        when(usuarios.findByEmail(u.getEmail())).thenReturn(Optional.of(u));
        PedidoRepository pedidos = mock(PedidoRepository.class);
        PedidoService service=new PedidoService(pedidos,repo,usuarios,
                mock(EntregaService.class),mock(AsaasSandboxService.class));
        PedidoRequestDTO dto=new PedidoRequestDTO();dto.setItens(List.of(item(9,2)));
        // Dois kits requerem 4 Colas; como há apenas 2, o UPDATE retorna 0.
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,
                ()->service.criar(u.getEmail(),dto)).getStatusCode());
        verify(repo, times(1)).debitarEstoqueSeDisponivel(1L, 4);
        verify(repo, never()).debitarEstoqueSeDisponivel(eq(2L), anyInt());
        verify(pedidos, never()).saveAndFlush(any(Pedido.class));
        assertEquals(2,a.getEstoque());assertEquals(9,b.getEstoque());
    }
}
