package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.dto.ProdutoRequestDTO;
import com.chamadelivery.backend.model.Produto;
import com.chamadelivery.backend.service.ProdutoService;
import com.chamadelivery.backend.service.ImagemProdutoService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin/produtos")
public class AdminProdutoController {
    private final ProdutoService produtos;
    private final ImagemProdutoService imagens;

    public AdminProdutoController(ProdutoService produtos, ImagemProdutoService imagens) {
        this.produtos = produtos;
        this.imagens = imagens;
    }

    @GetMapping
    public List<Produto> listar() { return produtos.listarParaAdmin(); }

    @PostMapping
    public Produto criar(@RequestBody ProdutoRequestDTO dto) { return produtos.salvar(dto); }

    /** Altera dados comerciais, mas NÃO substitui estoque, que possui operações próprias com lock. */
    @PutMapping("/{id}")
    public Produto editar(@PathVariable Long id, @RequestBody ProdutoRequestDTO dto) {
        return produtos.atualizarDetalhes(id, dto);
    }

    @PatchMapping("/{id}/desativar")
    public Produto desativar(@PathVariable Long id) { return produtos.desativar(id); }

    @PatchMapping("/{id}/ativar")
    public Produto ativar(@PathVariable Long id) { return produtos.ativar(id); }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        produtos.excluirSemHistorico(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/estoque")
    public Produto ajustarEstoque(@PathVariable Long id, @RequestBody Map<String, Integer> request) {
        Integer quantidade = request == null ? null : request.get("variacao");
        if (quantidade == null || quantidade == 0 || quantidade == Integer.MIN_VALUE)
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Informe uma variação de estoque diferente de zero");
        return quantidade > 0 ? produtos.adicionarEstoque(id, quantidade) : produtos.removerEstoque(id, -quantidade);
    }

    @PostMapping(value = "/imagem", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String,String> enviarImagem(@RequestParam("arquivo") MultipartFile arquivo) {
        return Map.of("imagemUrl", imagens.salvar(arquivo));
    }
}
