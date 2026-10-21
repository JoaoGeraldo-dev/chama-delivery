package com.chamadelivery.backend.service;

import com.chamadelivery.backend.dto.*;
import com.chamadelivery.backend.model.*;
import com.chamadelivery.backend.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

@Service
public class EntregaService {
    private final EnderecoRepository enderecos;
    private final ZonaEntregaRepository zonas;
    private final UsuarioRepository usuarios;
    public EntregaService(EnderecoRepository enderecos, ZonaEntregaRepository zonas, UsuarioRepository usuarios) {
        this.enderecos=enderecos; this.zonas=zonas; this.usuarios=usuarios;
    }
    private Usuario usuario(String email) {
        return usuarios.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Usuário não encontrado"));
    }
    public static String chave(String valor) {
        return EntregaTexto.chave(valor);
    }
    private EnderecoResponseDTO dto(Endereco e) {
        return new EnderecoResponseDTO(e.getId(),e.getLogradouro(),e.getNumero(),e.getComplemento(),
                e.getBairro(),e.getCidade(),e.getUf(),e.getCep(),e.getReferencia());
    }
    private ZonaEntregaResponseDTO dto(ZonaEntrega z) {
        return new ZonaEntregaResponseDTO(z.getId(),z.getBairro(),z.getCidade(),z.getUf(),z.getTaxa(),z.isAtivo());
    }
    @Transactional(readOnly=true)
    public List<EnderecoResponseDTO> meusEnderecos(String email) {
        return enderecos.findByUsuarioIdOrderByIdDesc(usuario(email).getId()).stream().map(this::dto).toList();
    }
    @Transactional(readOnly=true)
    public Endereco meuEndereco(String email, Long id) {
        return enderecos.findByIdAndUsuarioId(id,usuario(email).getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Endereço não encontrado"));
    }
    private void preencher(Endereco e, EnderecoRequestDTO body) {
        e.setLogradouro(body.getLogradouro().trim()); e.setNumero(body.getNumero().trim());
        e.setComplemento(body.getComplemento()==null ? null : body.getComplemento().trim());
        e.setBairro(body.getBairro().trim()); e.setCidade(body.getCidade().trim());
        e.setUf(body.getUf().trim().toUpperCase(Locale.ROOT));
        e.setCep(body.getCep().replace("-",""));
        e.setReferencia(body.getReferencia()==null ? null : body.getReferencia().trim());
    }
    @Transactional
    public EnderecoResponseDTO criarEndereco(String email, EnderecoRequestDTO body) {
        Endereco e=new Endereco(); e.setUsuario(usuario(email)); preencher(e,body);
        return dto(enderecos.save(e));
    }
    @Transactional
    public EnderecoResponseDTO editarEndereco(String email, Long id, EnderecoRequestDTO body) {
        Endereco e=meuEndereco(email,id); preencher(e,body); return dto(e);
    }
    @Transactional
    public void apagarEndereco(String email, Long id) {
        enderecos.delete(meuEndereco(email,id));
    }
    @Transactional(readOnly=true)
    public List<ZonaEntregaResponseDTO> zonasAtivas() { return zonas.findByAtivoTrueOrderByCidadeAscBairroAsc().stream().map(this::dto).toList(); }
    @Transactional(readOnly=true)
    public List<ZonaEntregaResponseDTO> todasZonas() { return zonas.findAllByOrderByCidadeAscBairroAsc().stream().map(this::dto).toList(); }
    private ZonaEntrega zonaPorEndereco(Endereco endereco) {
        return zonas.findByAtivoTrueOrderByCidadeAscBairroAsc().stream()
                .filter(z -> chave(z.getBairro()).equals(chave(endereco.getBairro())) &&
                             chave(z.getCidade()).equals(chave(endereco.getCidade())) &&
                             chave(z.getUf()).equals(chave(endereco.getUf())))
                .findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Ainda não entregamos neste bairro/cidade. Escolha um endereço atendido."));
    }
    @Transactional(readOnly=true)
    public CotacaoFreteDTO cotarEndereco(String email, Long enderecoId) {
        Endereco e=meuEndereco(email,enderecoId);
        ZonaEntrega z=zonaPorEndereco(e);
        return new CotacaoFreteDTO(e.getId(),z.getId(),z.getBairro(),z.getCidade(),z.getUf(),z.getTaxa());
    }
    @Transactional(readOnly=true)
    public BigDecimal fretePara(Endereco endereco) { return zonaPorEndereco(endereco).getTaxa(); }
    public static String resumoEndereco(Endereco e) {
        return e.getLogradouro()+", "+e.getNumero()+
                (e.getComplemento()==null||e.getComplemento().isBlank()?"":" - "+e.getComplemento())+
                " | "+e.getBairro()+" | "+e.getCidade()+"/"+e.getUf()+" | CEP "+e.getCep()+
                (e.getReferencia()==null||e.getReferencia().isBlank()?"":" | Referência: "+e.getReferencia());
    }
    private void preencherZona(ZonaEntrega z, ZonaEntregaRequestDTO body) {
        z.setBairro(body.getBairro().trim()); z.setCidade(body.getCidade().trim());
        z.setUf(body.getUf().trim().toUpperCase(Locale.ROOT)); z.setTaxa(body.getTaxa()); z.setAtivo(body.isAtivo());
    }
    private void impedirDuplicata(Long id, ZonaEntregaRequestDTO body) {
        boolean duplicada=zonas.findAllByOrderByCidadeAscBairroAsc().stream().anyMatch(z ->
                !z.getId().equals(id) && chave(z.getBairro()).equals(chave(body.getBairro())) &&
                chave(z.getCidade()).equals(chave(body.getCidade())) && chave(z.getUf()).equals(chave(body.getUf())));
        if (duplicada) throw new ResponseStatusException(HttpStatus.CONFLICT,"Já existe uma zona para esse bairro e cidade");
    }
    @Transactional
    public ZonaEntregaResponseDTO criarZona(ZonaEntregaRequestDTO body) {
        impedirDuplicata(null,body);
        ZonaEntrega z=new ZonaEntrega(); preencherZona(z,body); return dto(zonas.save(z));
    }
    @Transactional
    public ZonaEntregaResponseDTO editarZona(Long id, ZonaEntregaRequestDTO body) {
        ZonaEntrega z=zonas.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Zona não encontrada"));
        impedirDuplicata(id,body); preencherZona(z,body); return dto(z);
    }
}
