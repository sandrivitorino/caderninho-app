// Testes das máscaras da tela. Rodar com: node --test src/test/js/
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
const M = require('../../main/resources/static/js/mascaras.js');

test('telefone formata enquanto digita', () => {
  assert.equal(M.telefone('7'), '(7');
  assert.equal(M.telefone('7398'), '(73) 98');
  assert.equal(M.telefone('73981235678'), '(73) 98123-5678');
  assert.equal(M.telefone('7381235678'), '(73) 8123-5678');
  assert.equal(M.telefone(''), '');
});

test('telefone colado do WhatsApp perde o +55', () => {
  assert.equal(M.telefone('+55 73 98123-5678'), '(73) 98123-5678');
});

test('telefone com DDD 55 não perde o DDD', () => {
  assert.equal(M.telefone('(55) 99876-5432'), '(55) 99876-5432');
});

test('telefone para no 11º número', () => {
  assert.equal(M.telefone('739812356789999'), '(73) 98123-5678');
});

test('telefone antigo ganha o 9 ao sair do campo', () => {
  assert.equal(M.telefoneFinal('7381235678'), '(73) 98123-5678');
  assert.equal(M.telefoneFinal('(73) 98123-5678'), '(73) 98123-5678');
  assert.equal(M.telefoneFinal('1134567890'), '(11) 3456-7890'); // fixo: o servidor recusa
});

// Valor no estilo de app de banco: ela digita só números e os dois últimos são os centavos.
test('dinheiro: os dois últimos números são os centavos', () => {
  assert.equal(M.dinheiro('2734'), '27,34');
  assert.equal(M.dinheiro('5000'), '50,00');
  assert.equal(M.dinheiro('120000'), '1.200,00');
  assert.equal(M.dinheiro('12345678'), '123.456,78');
});

test('dinheiro: começo da digitação', () => {
  assert.equal(M.dinheiro('2'), '0,02');
  assert.equal(M.dinheiro('27'), '0,27');
  assert.equal(M.dinheiro('273'), '2,73');
  assert.equal(M.dinheiro(''), '');
  assert.equal(M.dinheiro('0'), '');
});

test('dinheiro: continuar digitando num valor já formatado', () => {
  assert.equal(M.dinheiro('27,345'), '273,45');
  assert.equal(M.dinheiro('1.200,000'), '12.000,00');
});

test('dinheiro: apagar o último número', () => {
  assert.equal(M.dinheiro('27,3'), '2,73');
});

test('dinheiro: valor que veio do servidor não muda', () => {
  assert.equal(M.dinheiro('205,50'), '205,50');
  assert.equal(M.dinheiro('1.200,00'), '1.200,00');
});

test('dinheiro ignora letras, R$, ponto e vírgula digitados', () => {
  assert.equal(M.dinheiro('R$ 85,00'), '85,00');
  assert.equal(M.dinheiro('0,05'), '0,05');
});

test('dinheiro: no máximo 11 números (R$ 999.999.999,99)', () => {
  assert.equal(M.dinheiro('123456789012345'), '123.456.789,01');
});

test('dinheiro colado: entende "85", "85,5" e "85.50" como reais', () => {
  assert.equal(M.dinheiroColado('85'), '85,00');
  assert.equal(M.dinheiroColado('85,5'), '85,50');
  assert.equal(M.dinheiroColado('85.50'), '85,50');
  assert.equal(M.dinheiroColado('R$ 1.230,00'), '1.230,00');
  assert.equal(M.dinheiroColado('1.230'), '1.230,00');
});

test('soma dos itens marcados no pagamento', () => {
  assert.equal(M.somar(['27,34', '120,00']), '147,34');
  assert.equal(M.somar(['1.200,00', '0,50']), '1.200,50');
  assert.equal(M.somar([]), '');
});

test('aviso do pagamento: quanto vai continuar devendo', () => {
  assert.equal(M.restante('570,00', '360,00'), 'Vai continuar devendo R$ 210,00');
  assert.equal(M.restante('55,00', '55,00'), 'Quita tudo');
  assert.equal(M.restante('50,00', '70,00'), 'Fica com crédito de R$ 20,00');
  assert.equal(M.restante('1.200,50', '0,50'), 'Vai continuar devendo R$ 1.200,00');
  assert.equal(M.restante('55,00', ''), '');
});

// Defeito real: ela digitou 350,00, marcou os itens (soma 384,90) e o valor virou 384,90 sem ela ver.
test('marcar itens nunca troca um valor que ela digitou', () => {
  // campo vazio ou com o valor que o próprio sistema colocou: recebe a soma
  assert.equal(M.valorAoMarcar('', '', '384,90'), '384,90');
  assert.equal(M.valorAoMarcar('52,40', '52,40', '27,34'), '27,34');
  // valor digitado por ela: fica
  assert.equal(M.valorAoMarcar('350,00', '384,90', '384,90'), '350,00');
  assert.equal(M.valorAoMarcar('350,00', '52,40', '384,90'), '350,00');
  // desmarcou tudo: não apaga o valor
  assert.equal(M.valorAoMarcar('120,00', '120,00', ''), '120,00');
});
