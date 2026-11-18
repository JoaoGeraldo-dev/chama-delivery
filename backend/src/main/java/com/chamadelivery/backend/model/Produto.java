package com.chamadelivery.backend.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(name = "produtos")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor

public class Produto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    private String descricao;

    @Column(nullable = false, precision = 20, scale = 2)
    private BigDecimal preco;

    @Column(nullable = false)
    private Integer estoque;

    /** Custo medio estimado, visivel somente no endpoint financeiro ADMIN. */
    @JsonIgnore
    @Column(name = "custo_unitario", precision = 14, scale = 2)
    private BigDecimal custoUnitario;

    @Column(length = 500)
    private String imagemUrl;

    /** Nulo apenas em produtos anteriores à classificação; os demais devem ser marcados pelo ADMIN. */
    @Column(name = "alcoolico")
    private Boolean alcoolico;

    /** Combos não têm estoque independente: a quantidade disponível vem das bebidas componentes. */
    @Column(name = "eh_combo")
    private Boolean combo = false;

    @OneToMany(mappedBy = "combo", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JsonIgnore
    private List<ComboComponente> comboComponentes = new ArrayList<>();

    @JsonIgnore
    public List<ComboComponente> getComboComponentes() { return comboComponentes; }

    @JsonProperty("combo")
    public boolean isCombo() { return Boolean.TRUE.equals(combo); }

    @JsonProperty("comboItens")
    public List<ComboItemView> getComboItens() {
        if (!isCombo() || comboComponentes == null) return List.of();
        return comboComponentes.stream().map(c -> new ComboItemView(
                c.getProduto().getId(), c.getProduto().getNome(), c.getQuantidade())).toList();
    }
    public record ComboItemView(Long produtoId, String nome, Integer quantidade) { }

    // JPA usa acesso por campo, não esta propriedade calculada.
    public Integer getEstoque() {
        if (!isCombo()) return estoque;
        if (comboComponentes == null || comboComponentes.isEmpty()) return 0;
        int disponivel = Integer.MAX_VALUE;
        for (ComboComponente componente : comboComponentes) {
            Produto parte = componente.getProduto();
            int qtd = componente.getQuantidade() == null ? 0 : componente.getQuantidade();
            if (parte == null || qtd <= 0 || !Boolean.TRUE.equals(parte.getAtivo()) || parte.isCombo()) return 0;
            disponivel = Math.min(disponivel, Math.max(0, parte.getEstoque()) / qtd);
        }
        return disponivel;
    }

    /** Combo alcoólico se qualquer um de seus componentes exigir maioridade. */
    @Transient
    public boolean isRestritoMaioridade() {
        if (ClassificacaoEtaria.restrito(alcoolico, categoria == null ? null : categoria.getNome())) return true;
        if (!isCombo()) return false;
        return comboComponentes == null || comboComponentes.isEmpty() || comboComponentes.stream()
                .anyMatch(c -> c.getProduto().isRestritoMaioridade());
    }

    /** Custo de cada combo fotografado na venda, nunca um custo editável independente. */
    @JsonIgnore
    public BigDecimal getCustoUnitario() {
        if (!isCombo()) return custoUnitario;
        if (comboComponentes == null || comboComponentes.isEmpty()) return null;
        BigDecimal custo = BigDecimal.ZERO;
        for (ComboComponente parte : comboComponentes) {
            BigDecimal valor = parte.getProduto().getCustoUnitario();
            if (valor == null) return null;
            custo = custo.add(valor.multiply(BigDecimal.valueOf(parte.getQuantidade())));
        }
        return custo;
    }

    @Column(nullable = false)
    private Boolean ativo = true;

    @ManyToOne
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;



}
