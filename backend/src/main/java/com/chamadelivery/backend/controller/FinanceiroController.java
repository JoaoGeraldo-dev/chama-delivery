package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.model.CompraEstoque;
import com.chamadelivery.backend.service.FinanceiroService;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/admin/financeiro")
public class FinanceiroController {
    private final FinanceiroService financeiro;
    public FinanceiroController(FinanceiroService financeiro) {this.financeiro=financeiro;}

    @GetMapping("/resumo")
    public FinanceiroService.Resumo resumo(@RequestParam(required=false) String mes) {
        return financeiro.resumo(mes);
    }
    @GetMapping("/produtos")
    public List<FinanceiroService.ProdutoCusto> produtos() {return financeiro.listarProdutos();}
    @PutMapping("/produtos/{id}/custo")
    public FinanceiroService.ProdutoCusto custo(@PathVariable Long id,
                                               @RequestBody FinanceiroService.CustoRequest req) {
        return financeiro.definirCusto(id,req);
    }
    @PostMapping("/compras")
    public CompraEstoque comprar(@RequestBody FinanceiroService.CompraRequest req) {
        return financeiro.registrarCompra(req);
    }
}
