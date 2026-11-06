-- CHAMA DELIVERY — MIGRAÇÃO ADITIVA PARA UM BANCO EXISTENTE (MySQL 8)
-- NÃO EXECUTE SEM BACKUP E SEM REVISAR O SCHEMA REAL.
-- Este script cobre APENAS o módulo financeiro. Outras diferenças entre
-- versões anteriores precisam ser verificadas antes de ativar ddl-auto=validate.
-- Se uma coluna/tabela já existir, pule o respectivo comando após comparar tipos.
-- NO BANCO DE TESTES VAZIO as tabelas podem ser criadas por Hibernate update.

ALTER TABLE produtos ADD COLUMN custo_unitario DECIMAL(14,2) NULL;
ALTER TABLE itens_pedido ADD COLUMN custo_unitario DECIMAL(14,2) NULL;

CREATE TABLE compras_estoque (
  id BIGINT NOT NULL AUTO_INCREMENT,
  produto_id BIGINT NOT NULL,
  produto_nome VARCHAR(120) NOT NULL,
  quantidade INT NOT NULL,
  custo_unitario DECIMAL(14,2) NOT NULL,
  total DECIMAL(18,2) NOT NULL,
  data_compra DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  INDEX idx_compras_estoque_data (data_compra)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
