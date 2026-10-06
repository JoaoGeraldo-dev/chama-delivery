package com.chamadelivery.backend.service;

import com.chamadelivery.backend.repository.PedidoRepository;
import com.chamadelivery.backend.repository.ProdutoRepository;
import com.chamadelivery.backend.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import com.chamadelivery.backend.dto.ItemPedidoRequestDTO;
import com.chamadelivery.backend.dto.ItemPedidoResponseDTO;
import com.chamadelivery.backend.dto.PedidoRequestDTO;
import com.chamadelivery.backend.dto.PedidoResponseDTO;
import com.chamadelivery.backend.model.ItemPedido;
import com.chamadelivery.backend.model.Pedido;
import com.chamadelivery.backend.model.PedidoStatus;
import com.chamadelivery.backend.model.Produto;
import com.chamadelivery.backend.model.Usuario;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
@Service
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final ProdutoRepository produtoRepository;
    private final UsuarioRepository usuarioRepository;

    public PedidoService(
            PedidoRepository pedidoRepository,
            ProdutoRepository produtoRepository,
            UsuarioRepository usuarioRepository
    ) {
        this.pedidoRepository = pedidoRepository;
        this.produtoRepository = produtoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional
    public PedidoResponseDTO criar(String email, PedidoRequestDTO dto){

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "usuario não encontrado"
                        )
                );

        Pedido pedido = new Pedido();

        pedido.setUsuario(usuario);
        pedido.setStatus(PedidoStatus.PENDENTE);
        pedido.setDataCriacao(LocalDateTime.now());
        pedido.setTotal(BigDecimal.ZERO);

        List<ItemPedido> itens = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        for(ItemPedidoRequestDTO itemDTO : dto.getItens()){
            Produto produto = produtoRepository.findById(itemDTO.getProdutoId())
                    .orElseThrow(()->
                            new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "Produto não encontrado"
                            )
                    );
            if(!produto.getAtivo()){
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Produto esta desativado"
                );
            }
            if(itemDTO.getQuantidade() == null || itemDTO.getQuantidade() <= 0){
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Quantidade inválida"
                );
            }
            if(produto.getEstoque() < itemDTO.getQuantidade()){
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Estoque insuficiente para o produto: " + produto.getNome()
                );
            }

            ItemPedido itemPedido = new ItemPedido();

            itemPedido.setPedido(pedido);
            itemPedido.setProduto(produto);
            itemPedido.setQuantidade(itemDTO.getQuantidade());
            itemPedido.setPrecoUnitario(produto.getPreco());

            itens.add(itemPedido);

            BigDecimal subtotal = produto.getPreco()
                    .multiply(BigDecimal.valueOf(itemDTO.getQuantidade()));
            total = total.add(subtotal);

            produto.setEstoque(
                    produto.getEstoque() - itemDTO.getQuantidade()
            );
        }
        pedido.setItens(itens);
        pedido.setTotal(total);

        Pedido pedidoSalvo = pedidoRepository.save(pedido);

        List<ItemPedidoResponseDTO> itensResponse = pedidoSalvo.getItens()
                .stream()
                .map(item -> new ItemPedidoResponseDTO(
                        item.getId(),
                        item.getProduto().getId(),
                        item.getProduto().getNome(),
                        item.getQuantidade(),
                        item.getPrecoUnitario()
                ))
                .toList();

        return new PedidoResponseDTO(
                pedidoSalvo.getId(),
                pedidoSalvo.getStatus(),
                pedidoSalvo.getDataCriacao(),
                pedidoSalvo.getTotal(),
                itensResponse
        );
    }

    public List<PedidoResponseDTO> listarMeusPedidos(String email) {

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Usuario não encontrado"
                        )
                );

        return pedidoRepository.findByUsuarioId(usuario.getId())
                .stream()
                .map(pedido -> {

                    List<ItemPedidoResponseDTO> itensResponse = pedido.getItens()
                            .stream()
                            .map(item -> new ItemPedidoResponseDTO(
                                    item.getId(),
                                    item.getProduto().getId(),
                                    item.getProduto().getNome(),
                                    item.getQuantidade(),
                                    item.getPrecoUnitario()
                            ))
                            .toList();

                    return new PedidoResponseDTO(
                            pedido.getId(),
                            pedido.getStatus(),
                            pedido.getDataCriacao(),
                            pedido.getTotal(),
                            itensResponse
                    );
                })
                .toList();
    }
}