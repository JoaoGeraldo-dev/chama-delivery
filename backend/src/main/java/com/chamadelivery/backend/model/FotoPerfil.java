package com.chamadelivery.backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

/** Avatar persistente no MySQL (imagem 320x320 PNG).
 * A pasta temporária do Render Free não serve para armazenar uploads. */
@Entity
@Table(name = "fotos_perfil")
public class FotoPerfil {
    @Id
    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Lob
    @Column(name = "imagem_png", nullable = false, columnDefinition = "LONGBLOB")
    private byte[] imagemPng;

    protected FotoPerfil() { }
    public FotoPerfil(Long usuarioId, byte[] imagemPng) {
        this.usuarioId = usuarioId;
        this.imagemPng = imagemPng;
    }
    public Long getUsuarioId() { return usuarioId; }
    public byte[] getImagemPng() { return imagemPng; }
}
