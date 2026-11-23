-- Segunda mensagem de cobrança: para quem já pagou uma parte e ainda deve.
ALTER TABLE configuracao ADD COLUMN modelo_mensagem_parcial TEXT;

UPDATE configuracao SET modelo_mensagem_parcial = 'Oi, {nome}! Tudo bem?
Recebemos parte do pagamento, R$ {pago}, no dia {data_pagamento}.
Ficou faltando R$ {valor} no açougue:
{itens}
Se preferir, pode pagar no Pix: {pix}.
Obrigada! 😊';
