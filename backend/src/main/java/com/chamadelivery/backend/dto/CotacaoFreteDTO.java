package com.chamadelivery.backend.dto;

import java.math.BigDecimal;
public record CotacaoFreteDTO(Long enderecoId, Long zonaId, String bairro, String cidade, String uf, BigDecimal frete) {}
