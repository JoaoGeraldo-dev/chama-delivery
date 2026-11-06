package com.chamadelivery.backend.controller;

import com.chamadelivery.backend.service.NotificacoesService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/notificacoes")
public class NotificacoesController {
    private final NotificacoesService notificacoes;
    public NotificacoesController(NotificacoesService notificacoes) { this.notificacoes = notificacoes; }

    @GetMapping
    public ResponseEntity<List<NotificacoesService.Aviso>> listar(Authentication auth) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(notificacoes.listar(auth.getName()));
    }

    @GetMapping("/nao-lidas")
    public ResponseEntity<Map<String,Long>> naoLidas(Authentication auth) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Map.of("quantidade", notificacoes.contarNaoLidas(auth.getName())));
    }

    @PatchMapping("/{id}/lida")
    public ResponseEntity<Void> lida(@PathVariable Long id, Authentication auth) {
        notificacoes.marcarLida(auth.getName(), id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/ler-todas")
    public ResponseEntity<Void> lerTodas(Authentication auth) {
        notificacoes.marcarTodasLidas(auth.getName());
        return ResponseEntity.noContent().build();
    }
}
