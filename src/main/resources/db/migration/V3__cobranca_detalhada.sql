-- Dívida trazida do caderno de papel: é sempre a mais antiga do cliente (os pagamentos a quitam primeiro).
ALTER TABLE venda_fiado ADD COLUMN do_caderno BOOLEAN NOT NULL DEFAULT FALSE;

-- Os "Saldo anterior" lançados até agora eram exatamente isso.
UPDATE venda_fiado SET do_caderno = TRUE, descricao = NULL WHERE descricao = 'Saldo anterior';

-- Mensagem padrão nova, com a lista do que está sendo cobrado ({itens}).
-- Só troca se ainda for o padrão antigo: um texto que ela já editou não é tocado.
UPDATE configuracao SET modelo_mensagem = 'Oi, {nome}! Tudo bem? Passando pra lembrar do valor de R$ {valor} do açougue:
{itens}
Se preferir, pode pagar no Pix: {pix}. Obrigada! 😊'
WHERE modelo_mensagem = 'Oi, {nome}! Tudo bem? Passando pra lembrar do valor de R$ {valor} do açougue, combinado pra {data}. Se preferir, pode pagar no Pix: {pix}. Obrigada! 😊';
