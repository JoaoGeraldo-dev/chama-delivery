package com.chamadelivery.backend.controller;
import com.chamadelivery.backend.dto.PedidoResponseDTO;
import com.chamadelivery.backend.dto.StatusPedidoRequestDTO;
import com.chamadelivery.backend.service.PedidoService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
@RestController
@RequestMapping("/admin/pedidos")
public class AdminPedidoController {
    private final PedidoService service;
    public AdminPedidoController(PedidoService service) { this.service = service; }
    @GetMapping
    public List<PedidoResponseDTO> listar() { return service.listarTodos(); }
    @PatchMapping("/{id}/confirmar-pagamento")
    public PedidoResponseDTO confirmarPagamento(@PathVariable Long id) {
        return service.marcarPagoNaEntrega(id);
    }
    @PatchMapping("/{id}/status")
    public PedidoResponseDTO mudarStatus(@PathVariable Long id, @RequestBody StatusPedidoRequestDTO body) {
        if (body == null || body.getStatus() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status obrigatório");
        return service.atualizarStatus(id, body.getStatus());
    }
}
