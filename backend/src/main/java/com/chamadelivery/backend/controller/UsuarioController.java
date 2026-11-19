package com.chamadelivery.backend.controller;
import com.chamadelivery.backend.dto.*;
import com.chamadelivery.backend.service.UsuarioService;
import com.chamadelivery.backend.service.FotoPerfilService;
import com.chamadelivery.backend.service.RecuperacaoEmailService;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import java.util.Map;
@RestController
@RequestMapping("/usuarios")
public class UsuarioController {
    private final UsuarioService usuarioService;
    private final FotoPerfilService fotos;
    private final com.chamadelivery.backend.service.RecuperacaoSenhaService recuperacao;
    public UsuarioController(UsuarioService usuarioService, FotoPerfilService fotos, com.chamadelivery.backend.service.RecuperacaoSenhaService recuperacao) {
        this.usuarioService = usuarioService;
        this.fotos = fotos;
        this.recuperacao = recuperacao;
    }

    @GetMapping("/me")
    public PerfilResponseDTO meuPerfil(Authentication auth) {
        return usuarioService.obterPerfil(auth.getName(), fotos);
    }

    @PatchMapping("/me")
    public PerfilResponseDTO atualizarPerfil(@RequestBody AtualizarPerfilDTO dto, Authentication auth) {
        return usuarioService.atualizarNome(auth.getName(), dto == null ? null : dto.nome(), fotos);
    }

    @PostMapping("/me/senha")
    public ResponseEntity<Void> alterarSenha(@RequestBody AlterarSenhaDTO dto, Authentication auth) {
        usuarioService.alterarSenha(auth.getName(), dto == null ? null : dto.senhaAtual(),
                dto == null ? null : dto.novaSenha());
        return ResponseEntity.noContent().build();
    }

    @GetMapping(value = "/me/foto", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> buscarFoto(Authentication auth) {
        Long id = usuarioService.obterPerfil(auth.getName(), fotos).id();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.IMAGE_PNG).body(fotos.ler(id));
    }

    @PostMapping(value = "/me/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PerfilResponseDTO enviarFoto(@RequestParam("foto") MultipartFile arquivo, Authentication auth) {
        Long id = usuarioService.obterPerfil(auth.getName(), fotos).id();
        fotos.salvar(id, arquivo);
        return usuarioService.obterPerfil(auth.getName(), fotos);
    }

    @DeleteMapping("/me/foto")
    public ResponseEntity<Void> excluirFoto(Authentication auth) {
        Long id = usuarioService.obterPerfil(auth.getName(), fotos).id();
        fotos.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping
    public UsuarioResponseDTO cadastrar(@RequestBody UsuarioRequestDTO dto) { return usuarioService.cadastrar(dto); }
    @GetMapping("/{id}")
    public UsuarioResponseDTO buscarPorId(@PathVariable Long id, Authentication auth) {
        UsuarioResponseDTO user = usuarioService.buscarResponsePorId(id);
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        if (!admin && !user.getEmail().equals(auth.getName())) throw new AccessDeniedException("Acesso negado");
        return user;
    }
    // Clientes antigos informam a data de nascimento somente quando forem comprar.
    @GetMapping("/maioridade")
    public Map<String, Boolean> consultarMaioridade(Authentication auth) {
        return usuarioService.consultarMaioridade(auth.getName());
    }
    @PostMapping("/maioridade")
    public Map<String, Boolean> confirmarMaioridade(@RequestBody MaioridadeRequestDTO dto, Authentication auth) {
        return usuarioService.confirmarMaioridade(auth.getName(),
                dto == null ? null : dto.getDataNascimento());
    }
    @PostMapping("/recuperacao/solicitar")
    public ResponseEntity<Void> solicitarRecuperacao(@RequestBody SolicitarRecuperacaoDTO dto) {
        try {
            recuperacao.solicitar(dto == null ? null : dto.email());
        } catch (RecuperacaoEmailService.FalhaEnvio ex) {
            // O serviço transacional já reverteu o token. A resposta continua genérica
            // para não revelar por status HTTP se a conta existe.
        }
        return ResponseEntity.accepted().cacheControl(CacheControl.noStore()).build();
    }

    @PostMapping("/recuperacao/redefinir")
    public ResponseEntity<Void> redefinirSenha(@RequestBody RedefinirSenhaDTO dto) {
        recuperacao.redefinir(dto == null ? null : dto.token(), dto == null ? null : dto.novaSenha());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/login")
    public LoginResponseDTO login(@RequestBody LoginRequestDTO dto) { return usuarioService.login(dto); }
}
