package com.chamadelivery.backend.service;

import com.chamadelivery.backend.dto.ProdutoRequestDTO;
import com.chamadelivery.backend.model.Categoria;
import com.chamadelivery.backend.model.Produto;
import com.chamadelivery.backend.repository.CategoriaRepository;
import com.chamadelivery.backend.repository.ProdutoRepository;
import com.chamadelivery.backend.repository.ItemPedidoRepository;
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
        return produtoRepository.save(produto);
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
        if (itensPedido.existsByProdutoId(id))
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
