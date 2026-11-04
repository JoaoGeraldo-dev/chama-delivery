package com.chamadelivery.backend.service;

import com.chamadelivery.backend.dto.PerfilResponseDTO;
import com.chamadelivery.backend.dto.LoginRequestDTO;
import com.chamadelivery.backend.dto.LoginResponseDTO;
import com.chamadelivery.backend.dto.UsuarioRequestDTO;
import com.chamadelivery.backend.dto.UsuarioResponseDTO;
import com.chamadelivery.backend.model.Role;
import com.chamadelivery.backend.model.Usuario;
import com.chamadelivery.backend.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import java.time.LocalDate;
import java.util.Map;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TentativasLoginService tentativas;

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder, JwtService jwtService, TentativasLoginService tentativas){
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tentativas = tentativas;
    }

    @Transactional(readOnly = true)
    public PerfilResponseDTO obterPerfil(String email, FotoPerfilService fotos) {
        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado"));
        return new PerfilResponseDTO(usuario.getId(), usuario.getNome(), usuario.getEmail(),
                usuario.getRole(), fotos.existe(usuario.getId()));
    }

    @Transactional
    public PerfilResponseDTO atualizarNome(String email, String nome, FotoPerfilService fotos) {
        String novoNome = nome == null ? "" : nome.trim().replaceAll("\\s+", " ");
        if (novoNome.length() < 2 || novoNome.length() > 100)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nome deve ter de 2 a 100 caracteres");
        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado"));
        usuario.setNome(novoNome);
        usuarioRepository.save(usuario);
        return new PerfilResponseDTO(usuario.getId(), usuario.getNome(), usuario.getEmail(),
                usuario.getRole(), fotos.existe(usuario.getId()));
    }

    @Transactional
    public void alterarSenha(String email, String atual, String nova) {
        if (atual == null || nova == null || nova.length() < 8 || nova.length() > 128 || atual.equals(nova))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nova senha deve ter 8 a 128 caracteres e ser diferente da atual");
        Usuario usuario = usuarioRepository.findByEmailForUpdate(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado"));
        if (usuario.getRole() == Role.ADMIN && (nova.length() < 12 || !nova.matches("(?s).*\\p{L}.*") || !nova.matches("(?s).*\\d.*")))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Senha ADMIN precisa de 12 caracteres, letras e números");
        if (!passwordEncoder.matches(atual, usuario.getSenha()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Senha atual incorreta");
        usuario.setSenha(passwordEncoder.encode(nova));
        usuario.setSessaoVersao(java.util.UUID.randomUUID().toString());
        usuario.setRecuperacaoTokenHash(null);
        usuario.setRecuperacaoExpiraEm(null);
        usuarioRepository.save(usuario);
    }

    public static boolean maiorDeIdade(LocalDate nascimento) {
        return RegraIdade.maiorDeIdade(nascimento);
    }

    private static void exigirNascimentoValido(LocalDate nascimento) {
        if (!RegraIdade.nascimentoValido(nascimento)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Informe uma data de nascimento válida para criar a conta");
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Boolean> consultarMaioridade(String email) {
        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario não encontrado"));
        return Map.of("maioridadeConfirmada", maiorDeIdade(usuario.getDataNascimento()),
                "dataNascimentoInformada", RegraIdade.nascimentoValido(usuario.getDataNascimento()));
    }

    @Transactional
    public Map<String, Boolean> confirmarMaioridade(String email, LocalDate nascimento) {
        exigirNascimentoValido(nascimento);
        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario não encontrado"));
        if (usuario.getDataNascimento() != null && !usuario.getDataNascimento().equals(nascimento)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Data de nascimento já registrada. Contate o suporte para corrigir");
        }
        usuario.setDataNascimento(nascimento);
        usuarioRepository.save(usuario);
        return Map.of("maioridadeConfirmada", maiorDeIdade(nascimento),
                "dataNascimentoInformada", true);
    }

    public UsuarioResponseDTO cadastrar(UsuarioRequestDTO dto){
        if (dto == null || dto.getNome() == null || dto.getNome().isBlank() || dto.getEmail() == null
                || !dto.getEmail().contains("@") || dto.getSenha() == null || dto.getSenha().length() < 8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe nome, email e senha com pelo menos 8 caracteres");
        }
        exigirNascimentoValido(dto.getDataNascimento());
        dto.setEmail(dto.getEmail().trim().toLowerCase(java.util.Locale.ROOT));
        if(usuarioRepository.existsByEmail(dto.getEmail())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email ja cadastrado"
            );

        }
            Usuario usuario = new Usuario();


            usuario.setNome(dto.getNome());
            usuario.setEmail(dto.getEmail());
            usuario.setSenha(passwordEncoder.encode(dto.getSenha()));
            usuario.setDataNascimento(dto.getDataNascimento());
            usuario.setRole(Role.CLIENTE);
            usuario.setSessaoVersao(java.util.UUID.randomUUID().toString());

            Usuario usuarioSalvo = usuarioRepository.save(usuario);

            return new UsuarioResponseDTO(
                    usuarioSalvo.getId(),
                    usuarioSalvo.getNome(),
                    usuarioSalvo.getEmail(),
                    usuarioSalvo.getRole()
            );
        }

        public Usuario buscarPorId(Long id){
        return usuarioRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Usuario não encontrado"
                        )
                );

    }

    public UsuarioResponseDTO buscarResponsePorId(Long id){
        Usuario usuario = buscarPorId(id);

        return new UsuarioResponseDTO(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getRole()
        );
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponseDTO> listarAdministradores() {
        return usuarioRepository.findByRoleOrderByNomeAsc(Role.ADMIN).stream()
                .map(u -> new UsuarioResponseDTO(u.getId(), u.getNome(), u.getEmail(), u.getRole()))
                .toList();
    }

    /** Revoga apenas a permissão, nunca apaga pedidos ou dados históricos. */
    @Transactional
    public void revogarAdministrador(String solicitanteEmail, Long alvoId) {
        Usuario solicitante = usuarioRepository.findByEmail(solicitanteEmail).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado"));
        if (solicitante.getRole() != Role.ADMIN)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado");
        Usuario alvo = usuarioRepository.findByIdForUpdate(alvoId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Administrador não encontrado"));
        if (alvo.getId().equals(solicitante.getId()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Não é permitido remover seu próprio acesso");
        if (alvo.getRole() != Role.ADMIN)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Essa conta não é ADMIN");
        if (usuarioRepository.countByRole(Role.ADMIN) < 2)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "É necessário manter pelo menos um ADMIN");
        alvo.setRole(Role.CLIENTE);
        alvo.setSessaoVersao(java.util.UUID.randomUUID().toString());
        alvo.setRecuperacaoTokenHash(null);
        alvo.setRecuperacaoExpiraEm(null);
        alvo.setRecuperacaoSolicitadaEm(null);
        usuarioRepository.saveAndFlush(alvo);
    }

    @Transactional
    public LoginResponseDTO login(LoginRequestDTO dto){
        if (dto == null || dto.getEmail() == null || dto.getSenha() == null
                || dto.getEmail().length() > 254 || dto.getSenha().length() > 128) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Email ou senha inválidos");
        }
        String email = dto.getEmail().trim().toLowerCase(java.util.Locale.ROOT);
        if (!email.contains("@") || tentativas.bloqueado(email))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Email ou senha inválidos. Se houve muitas tentativas, tente novamente mais tarde.");
        Usuario usuario = usuarioRepository.findByEmail(email).orElse(null);
        if (usuario == null || !passwordEncoder.matches(dto.getSenha(), usuario.getSenha())) {
            tentativas.registrarFalha(email);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Email ou senha inválidos. Se houve muitas tentativas, tente novamente mais tarde.");
        }
        tentativas.limpar(email);
        // A V09.3 não emitia versão de sessão. Criar apenas na primeira autenticação
        // preserva valores VARCHAR(36) que já existam no banco da Aiven.
        if (usuario.getSessaoVersao() == null || usuario.getSessaoVersao().isBlank()) {
            usuario.setSessaoVersao(java.util.UUID.randomUUID().toString());
            usuarioRepository.saveAndFlush(usuario);
        }
        String token = jwtService.gerarToken(usuario);

        return new LoginResponseDTO(
                token,
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getRole()

        );

    }

}


