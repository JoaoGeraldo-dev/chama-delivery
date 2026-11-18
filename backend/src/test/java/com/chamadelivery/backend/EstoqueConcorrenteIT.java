package com.chamadelivery.backend;

import com.chamadelivery.backend.dto.ItemPedidoRequestDTO;
import com.chamadelivery.backend.dto.PedidoRequestDTO;
import com.chamadelivery.backend.dto.CheckoutPagamentoDTO;
import com.chamadelivery.backend.dto.PedidoResponseDTO;
import com.chamadelivery.backend.model.Categoria;
import com.chamadelivery.backend.model.Endereco;
import com.chamadelivery.backend.model.ZonaEntrega;
import com.chamadelivery.backend.model.FormaPagamento;
import com.chamadelivery.backend.model.StatusPagamento;
import com.chamadelivery.backend.model.Produto;
import com.chamadelivery.backend.model.Role;
import com.chamadelivery.backend.model.Usuario;
import com.chamadelivery.backend.repository.CategoriaRepository;
import com.chamadelivery.backend.repository.PedidoRepository;
import com.chamadelivery.backend.repository.ProdutoRepository;
import com.chamadelivery.backend.repository.UsuarioRepository;
import com.chamadelivery.backend.repository.EnderecoRepository;
import com.chamadelivery.backend.repository.ZonaEntregaRepository;
import com.chamadelivery.backend.service.PedidoService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Teste DE INTEGRAÇÃO de duas compras concorrentes.
 * Opt-in para proteger bancos existentes: habilite CHAMA_TEST_DB_URL apontando
 * SOMENTE para um MySQL descartável chamado chama_delivery_teste.
 * A configuração create-drop apaga tabelas DESTE BANCO DE TESTE.
 * Não executa por padrão em mvn test.
 */
@EnabledIfEnvironmentVariable(named = "CHAMA_TEST_DB_URL", matches = ".+chama_delivery_teste.*")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class EstoqueConcorrenteIT {
    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        String url = System.getenv("CHAMA_TEST_DB_URL");
        if (url == null || !url.matches("^jdbc:mysql://[^/]+/chama_delivery_teste(?:\\?.*)?$")) {
            throw new IllegalStateException("A URL de teste deve usar EXATAMENTE o banco chama_delivery_teste");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("CHAMA_TEST_DB_USER", "root"));
        registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("CHAMA_TEST_DB_PASSWORD", ""));
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("jwt.secret", () -> "chama-somente-teste-de-integracao-nao-usar-em-producao-123456789");
    }

    @Autowired private PedidoService service;
    @Autowired private ProdutoRepository produtos;
    @Autowired private CategoriaRepository categorias;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private PedidoRepository pedidos;
    @Autowired private EnderecoRepository enderecos;
    @Autowired private ZonaEntregaRepository zonas;

    @Test
    void ultimaUnidadeNaoPodeSerVendidaDuasVezes() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Categoria categoria = new Categoria();
        categoria.setNome("Estoque teste " + suffix);
        categoria = categorias.saveAndFlush(categoria);
        Produto produto = new Produto();
        produto.setNome("Produto teste " + suffix);
        produto.setCategoria(categoria);
        produto.setPreco(new BigDecimal("7.99"));
        produto.setEstoque(1);
        produto.setAtivo(true);
        produto.setAlcoolico(false);
        produto = produtos.saveAndFlush(produto);
        Usuario usuario = new Usuario();
        usuario.setNome("Cliente de teste");
        usuario.setEmail("concorrente-" + suffix + "@teste.local");
        usuario.setSenha("SOMENTE-TESTE-NUNCA-USAR-LOGIN");
        usuario.setDataNascimento(LocalDate.of(1990,1,1));
        usuario.setRole(Role.CLIENTE);
        usuarios.saveAndFlush(usuario);
        final Long produtoId = produto.getId();
        final String email = usuario.getEmail();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch inicio = new CountDownLatch(1);
        AtomicInteger sucessos = new AtomicInteger();
        AtomicInteger conflitos = new AtomicInteger();
        try {
            Callable<Void> comprar = () -> {
                inicio.await();
                PedidoRequestDTO dto = new PedidoRequestDTO();
                ItemPedidoRequestDTO item = new ItemPedidoRequestDTO();
                item.setProdutoId(produtoId);
                item.setQuantidade(1);
                dto.setItens(java.util.List.of(item));
                try {
                    service.criar(email, dto);
                    sucessos.incrementAndGet();
                } catch (ResponseStatusException ex) {
                    assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
                    conflitos.incrementAndGet();
                }
                return null;
            };
            Future<Void> a = executor.submit(comprar);
            Future<Void> b = executor.submit(comprar);
            inicio.countDown();
            a.get(20, TimeUnit.SECONDS);
            b.get(20, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }
        assertEquals(1, sucessos.get(), "Apenas um pedido pode ser criado");
        assertEquals(1, conflitos.get(), "O segundo deve receber conflito de estoque");
        assertEquals(0, produtos.findById(produtoId).orElseThrow().getEstoque());
        assertEquals(1, pedidos.findByUsuarioIdOrderByDataCriacaoDesc(usuario.getId()).size());
    }
    @Test
    void doisCliquesNoMesmoCheckoutNaoCriamDoisPedidos() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0,8);
        Categoria cat = new Categoria(); cat.setNome("TesteCheckout" + suffix);
        cat = categorias.saveAndFlush(cat);
        Produto produto = new Produto(); produto.setNome("Refri " + suffix);produto.setCategoria(cat);
        produto.setPreco(new BigDecimal("6.00"));produto.setEstoque(2);produto.setAtivo(true);produto.setAlcoolico(false);
        produto = produtos.saveAndFlush(produto);
        Usuario u = new Usuario();u.setNome("Cliente idem");u.setEmail("idem-"+suffix+"@teste.local");
        u.setSenha("APENAS-TESTE");u.setRole(Role.CLIENTE);u.setDataNascimento(LocalDate.of(1990,1,1));
        u = usuarios.saveAndFlush(u);
        ZonaEntrega z = new ZonaEntrega();z.setBairro("Centro"+suffix);z.setCidade("Cidade"+suffix);
        z.setUf("MG");z.setTaxa(new BigDecimal("5.00"));z.setAtivo(true);zonas.saveAndFlush(z);
        Endereco e = new Endereco(); e.setUsuario(u);e.setLogradouro("Rua do teste");e.setNumero("5");
        e.setBairro("Centro"+suffix);e.setCidade("Cidade"+suffix);e.setUf("MG");e.setCep("12345678");
        e = enderecos.saveAndFlush(e);
        ItemPedidoRequestDTO item=new ItemPedidoRequestDTO();item.setProdutoId(produto.getId());item.setQuantidade(1);
        CheckoutPagamentoDTO request=new CheckoutPagamentoDTO(e.getId(),java.util.List.of(item),
            FormaPagamento.CARTAO_ENTREGA,null,UUID.randomUUID().toString());
        String email=u.getEmail();Long idProduto=produto.getId();
        ExecutorService pool=Executors.newFixedThreadPool(2);
        CountDownLatch gate=new CountDownLatch(1);
        try {
            Callable<PedidoResponseDTO> call=()->{gate.await();return service.checkoutPagamento(email,request);};
            var primeiro=pool.submit(call);var segundo=pool.submit(call);gate.countDown();
            PedidoResponseDTO a=primeiro.get(20,TimeUnit.SECONDS);
            PedidoResponseDTO b=segundo.get(20,TimeUnit.SECONDS);
            assertEquals(a.getId(),b.getId());
            assertEquals(StatusPagamento.PENDENTE_NA_ENTREGA,a.getStatusPagamento());
            assertEquals(1,produtos.findById(idProduto).orElseThrow().getEstoque());
            assertEquals(1,pedidos.findByUsuarioIdOrderByDataCriacaoDesc(u.getId()).size());
        } finally {pool.shutdownNow();}
    }

}
