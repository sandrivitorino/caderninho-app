-- Dívida trazida do caderno de papel: é sempre a mais antiga do cliente (os pagamentos a quitam primeiro).
ALTER TABLE venda_fiado ADD COLUMN do_caderno BOOLEAN NOT NULL DEFAULT FALSE;

-- Os "Saldo anterior" lançados até agora eram exatamente isso.
UPDATE venda_fiado SET do_caderno = TRUE, descricao = NULL WHERE descricao = 'Saldo anterior';
