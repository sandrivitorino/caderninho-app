-- Quais vendas cada pagamento quitou, quando ela escolhe os itens na hora de registrar.
-- Pagamento sem linhas aqui continua quitando as compras mais antigas primeiro.
CREATE TABLE pagamento_venda (
    pagamento_id BIGINT NOT NULL REFERENCES pagamento (id),
    venda_id     BIGINT NOT NULL REFERENCES venda_fiado (id),
    PRIMARY KEY (pagamento_id, venda_id)
);
