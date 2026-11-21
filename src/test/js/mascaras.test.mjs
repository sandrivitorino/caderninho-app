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

test('dinheiro ganha pontos de milhar', () => {
  assert.equal(M.dinheiroDigitando('1200'), '1.200');
  assert.equal(M.dinheiroDigitando('1200000'), '1.200.000');
  assert.equal(M.dinheiroDigitando('85'), '85');
});

test('dinheiro: vírgula de centavos com no máximo 2 casas', () => {
  assert.equal(M.dinheiroDigitando('1200,5'), '1.200,5');
  assert.equal(M.dinheiroDigitando('1.200,567'), '1.200,56');
  assert.equal(M.dinheiroDigitando(',5'), '0,5');
});

test('dinheiro: ponto digitado no teclado vira vírgula', () => {
  assert.equal(M.dinheiroDigitando('85.', true), '85,');
});

test('dinheiro: apagar um dígito não transforma o ponto de milhar em vírgula', () => {
  assert.equal(M.dinheiroDigitando('1.20'), '120');
});

test('dinheiro ignora letras, R$ e zeros à esquerda', () => {
  assert.equal(M.dinheiroDigitando('R$ 85'), '85');
  assert.equal(M.dinheiroDigitando('0085'), '85');
});

test('dinheiro completa os centavos ao sair do campo', () => {
  assert.equal(M.dinheiroFinal('1.200'), '1.200,00');
  assert.equal(M.dinheiroFinal('1.200,5'), '1.200,50');
  assert.equal(M.dinheiroFinal('85,'), '85,00');
  assert.equal(M.dinheiroFinal(''), '');
});
