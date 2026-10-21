package com.chamadelivery.backend.service;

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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder, JwtService jwtService){
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    // A idade é validada novamente no pedido; o frontend sozinho não é uma proteção.
    public static boolean maiorDeIdade(LocalDate nascimento) {
        LocalDate hoje = LocalDate.now();
        return nascimento != null && !nascimento.isAfter(hoje.minusYears(18))
                && !nascimento.isBefore(hoje.minusYears(120));
    }

    private static void exigirMaioridade(LocalDate nascimento) {
        if (!maiorDeIdade(nascimento)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Para comprar bebidas, informe uma data de nascimento válida (18 anos ou mais)");
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Boolean> consultarMaioridade(String email) {
        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario não encontrado"));
        return Map.of("maioridadeConfirmada", maiorDeIdade(usuario.getDataNascimento()));
    }

    @Transactional
    public Map<String, Boolean> confirmarMaioridade(String email, LocalDate nascimento) {
        exigirMaioridade(nascimento);
        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario não encontrado"));
        if (usuario.getDataNascimento() != null && !usuario.getDataNascimento().equals(nascimento)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Data de nascimento já registrada. Contate o suporte para corrigir");
        }
        usuario.setDataNascimento(nascimento);
        usuarioRepository.save(usuario);
        return Map.of("maioridadeConfirmada", true);
    }

    public UsuarioResponseDTO cadastrar(UsuarioRequestDTO dto){
        if (dto == null || dto.getNome() == null || dto.getNome().isBlank() || dto.getEmail() == null
                || !dto.getEmail().contains("@") || dto.getSenha() == null || dto.getSenha().length() < 8) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe nome, email e senha com pelo menos 8 caracteres");
        }
        exigirMaioridade(dto.getDataNascimento());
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

    public LoginResponseDTO login(LoginRequestDTO dto){

        Usuario usuario = usuarioRepository.findByEmail(dto.getEmail())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "Email ou senha invalidos"
                        )
                );

        Boolean senhaCorreta = passwordEncoder.matches(
                dto.getSenha(),
                usuario.getSenha()

        );

        if (!senhaCorreta){
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Email ou senha invalidos"
            );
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


