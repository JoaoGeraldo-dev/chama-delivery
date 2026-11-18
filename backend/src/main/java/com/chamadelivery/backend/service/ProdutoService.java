package com.chamadelivery.backend.service;

import com.chamadelivery.backend.dto.ProdutoRequestDTO;
import com.chamadelivery.backend.model.Categoria;
import com.chamadelivery.backend.model.Produto;
import com.chamadelivery.backend.repository.CategoriaRepository;
import com.chamadelivery.backend.repository.ProdutoRepository;
import com.chamadelivery.backend.repository.ItemPedidoRepository;
import com.chamadelivery.backend.repository.ComboComponenteRepository;
import com.chamadelivery.backend.repository.ItemPedidoComponenteRepository;
import com.chamadelivery.backend.model.ComboComponente;
import com.chamadelivery.backend.dto.ComboItemRequestDTO;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ProdutoService{

    private final ProdutoRepository produtoRepository;
    private final CategoriaRepository categoriaRepository;
    private final ItemPedidoRepository itensPedido;
    private ComboComponenteRepository componentes;
    private ItemPedidoComponenteRepository historicoComponentes;

    // Mantém compatibilidade com os testes existentes que constroem o serviço manualmente.
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setDependenciasCombo(ComboComponenteRepository componentes,
                                    ItemPedidoComponenteRepository historicoComponentes) {
        this.componentes = componentes;
        this.historicoComponentes = historicoComponentes;
    }

    public ProdutoService(ProdutoRepository produtoRepository, CategoriaRepository categoriaRepository, ItemPedidoRepository itensPedido){
        this.produtoRepository = produtoRepository;
        this.categoriaRepository = categoriaRepository;
        this.itensPedido = itensPedido;
    }

    @Transactional
    public Produto salvar(ProdutoRequestDTO dto){
        validarProduto(dto);
        Categoria categoria = categoriaRepository
                .findById(dto.getCategoriaId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Categoria não encontrada"
                        )
                );

        Produto produto = new Produto();

        produto.setNome(dto.getNome().trim());
        produto.setDescricao(dto.getDescricao());
        produto.setPreco(dto.getPreco());
        produto.setEstoque(dto.getEstoque());
        produto.setImagemUrl(dto.getImagemUrl());
        produto.setAtivo(dto.getAtivo() == null ? true : dto.getAtivo());
        // Falha segura: produto novo sem classificação é restrito até o ADMIN classificá-lo.
        produto.setAlcoolico(dto.getAlcoolico() == null ? true : dto.getAlcoolico());
        produto.setCategoria(categoria);
        configurarCombo(produto, dto, categoria);
        return produtoRepository.save(produto);
    }

    @Transactional(readOnly = true)
    public List<Produto> listarParaAdmin() {
        return produtoRepository.findAllByOrderByNomeAsc();
    }

    /** Não altera estoque: ajuste por variação bloqueada para evitar sobrescrever uma compra concorrente. */
    @Transactional
    public Produto atualizarDetalhes(Long id, ProdutoRequestDTO dto) {
        validarDetalhes(dto);
        Produto produto = produtoRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Produto não encontrado"));
        Categoria categoria = categoriaRepository.findById(dto.getCategoriaId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Categoria não encontrada"));
        produto.setNome(dto.getNome().trim());
        produto.setDescricao(dto.getDescricao() == null ? null : dto.getDescricao().trim());
        produto.setPreco(dto.getPreco());
        produto.setImagemUrl(dto.getImagemUrl());
        produto.setAtivo(dto.getAtivo() == null ? produto.getAtivo() : dto.getAtivo());
        produto.setAlcoolico(dto.getAlcoolico() == null ? produto.getAlcoolico() : dto.getAlcoolico());
        produto.setCategoria(categoria);
        configurarCombo(produto, dto, categoria);
        return produtoRepository.save(produto);
    }

    /** Montagem de kits exclusivamente com produtos físicos; rejeita ciclos, duplicações e itens inativos. */
    private void configurarCombo(Produto produto, ProdutoRequestDTO dto, Categoria categoria) {
        boolean categoriaCombo = "combos".equalsIgnoreCase(categoria.getNome().trim());
        List<ComboItemRequestDTO> receita = dto.getComboItens();
        if (!categoriaCombo) {
            if (receita != null && !receita.isEmpty())
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Componentes só podem ser cadastrados na categoria Combos");
            if (produto.isCombo())
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Para transformar um combo em bebida, desative o combo e cadastre outro produto");
            return;
        }
        if (receita == null || receita.size() < 2 || receita.size() > 30)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Um combo precisa ter de 2 a 30 bebidas componentes");
        Set<Long> ids = new HashSet<>();
        List<ComboComponente> novos = new ArrayList<>();
        for (ComboItemRequestDTO item : receita) {
            if (item == null || item.produtoId() == null || item.quantidade() == null ||
                    item.quantidade() < 1 || item.quantidade() > 1000 || !ids.add(item.produtoId()) ||
                    item.produtoId().equals(produto.getId()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receita de combo inválida");
            Produto bebida = produtoRepository.findById(item.produtoId()).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.BAD_REQUEST, "Bebida do combo não encontrada"));
            if (bebida.isCombo() || !Boolean.TRUE.equals(bebida.getAtivo()))
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "O combo só pode conter bebidas físicas ativas, sem combos dentro de combos");
            ComboComponente componente = new ComboComponente();
            componente.setCombo(produto);
            componente.setProduto(bebida);
            componente.setQuantidade(item.quantidade());
            novos.add(componente);
        }
        // Classificação etária deve incluir todos os componentes, mesmo se o formulário indicar sem álcool.
        if (Boolean.FALSE.equals(dto.getAlcoolico()) &&
                novos.stream().anyMatch(c -> c.getProduto().isRestritoMaioridade()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Combo contendo álcool precisa ser marcado como alcoólico");
        if (!produto.isCombo() && produto.getId() != null &&
                (itensPedido.existsByProdutoId(produto.getId()) ||
                 (componentes != null && componentes.existsByProdutoId(produto.getId())) ||
                 (historicoComponentes != null && historicoComponentes.existsByProdutoId(produto.getId()))))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Bebida já usada em pedidos ou kits: cadastre um combo novo em vez de converter");
        produto.setCombo(true);
        produto.setEstoque(0); // Estoque derivado, nunca cadastrado manualmente.
        if (produto.getComboComponentes() == null) produto.setComboComponentes(new ArrayList<>());
        // Preserva registros existentes para evitar conflito da restrição unique durante a edição.
        var antigos = produto.getComboComponentes();
        var idsNovos = new HashSet<Long>();
        for (ComboComponente novo : novos) {
            Long chave = novo.getProduto().getId();
            idsNovos.add(chave);
            ComboComponente existente = antigos.stream()
                    .filter(c -> c.getProduto().getId().equals(chave)).findFirst().orElse(null);
            if (existente != null) existente.setQuantidade(novo.getQuantidade());
            else antigos.add(novo);
        }
        antigos.removeIf(c -> !idsNovos.contains(c.getProduto().getId()));
    }

    private static void impedirEstoqueManualEmCombo(Produto produto) {
        if (produto.isCombo()) throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Combos usam o estoque das bebidas. Ajuste o estoque dos componentes.");
    }

    private void validarDetalhes(ProdutoRequestDTO dto) {
        if (dto == null || dto.getCategoriaId() == null || dto.getNome() == null || dto.getNome().isBlank()
                || dto.getNome().length() > 120 || (dto.getDescricao() != null && dto.getDescricao().length() > 1500)
                || dto.getPreco() == null || dto.getPreco().signum() < 0
                || dto.getPreco().scale() > 2 || dto.getPreco().compareTo(new java.math.BigDecimal("9999999.99")) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dados de produto inválidos");
        }
        String url = dto.getImagemUrl();
        if (url != null && !url.isBlank() && (url.length() > 500 || !(
                url.matches("/media/produtos/[0-9a-fA-F-]{36}\\.(png|jpg)") ||
                url.matches("assets/img/[a-zA-Z0-9-]+\\.svg") ||
                url.matches("https://[a-zA-Z0-9./_?&=%+:#-]+")))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "URL de foto não permitida");
        }
    }

    private void validarProduto(ProdutoRequestDTO dto) {
        validarDetalhes(dto);
        if (dto.getEstoque() == null || dto.getEstoque() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Estoque inicial inválido");
        }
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

    /** Compatibilidade com o PUT antigo: altera dados comerciais, sem sobrescrever estoque. */
    @Transactional
    public Produto atualizar(Long id, ProdutoRequestDTO dto) {
        return atualizarDetalhes(id, dto);
    }

    @Transactional
    public Produto desativar(Long id){
        Produto produto = produtoRepository.findByIdForUpdate(id)
                .orElseThrow(()->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Produto nao encontrado")
                );
        produto.setAtivo(false);

        return produtoRepository.save(produto);
    }

    /** Exclusão definitiva apenas de cadastros jamais usados em pedidos.
     * O lock é compartilhado com o checkout, evitando excluir durante uma venda.
     * Histórico nunca deve ser apagado em cascata.
     */
    @Transactional
    public void excluirSemHistorico(Long id) {
        Produto produto = produtoRepository.findByIdForUpdate(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Produto não encontrado"));
        if (itensPedido.existsByProdutoId(id) ||
                (componentes != null && componentes.existsByProdutoId(id)) ||
                (historicoComponentes != null && historicoComponentes.existsByProdutoId(id)))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Produto presente no histórico de pedidos: use Desativar em vez de Excluir");
        produtoRepository.delete(produto);
        produtoRepository.flush();
        // Não exclui a foto: URLs podem ser reutilizadas por outros produtos.
    }

    @Transactional
    public Produto ativar(Long id) {
        Produto produto = produtoRepository.findByIdForUpdate(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Produto não encontrado"));
        produto.setAtivo(true);
        return produtoRepository.save(produto);
    }

    public List<Produto> listarTodos(){

        return produtoRepository.findByAtivoTrue();
    }

    @Transactional
    public Produto adicionarEstoque(Long id, Integer quantidade){
        Produto produto = produtoRepository.findByIdForUpdate(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "produto nao encontrado"
                        )
                );

        impedirEstoqueManualEmCombo(produto);
        if(quantidade == null || quantidade <= 0){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Quantidade deve ser maior que zero"
            );
        }

        int novoEstoque;
        try { novoEstoque = Math.addExact(produto.getEstoque(), quantidade); }
        catch (ArithmeticException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Estoque inválido"); }
        produto.setEstoque(novoEstoque);
        return produtoRepository.save(produto);
    }

    @Transactional
    public Produto removerEstoque(Long id, Integer quantidade){
        Produto produto = produtoRepository.findByIdForUpdate(id)
                .orElseThrow(()->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Produto não encontrado"
                        )
                );
        impedirEstoqueManualEmCombo(produto);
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
