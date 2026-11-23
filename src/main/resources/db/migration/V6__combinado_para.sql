-- Dia que o cliente combinou pagar, quando ela registra "Já cobrei → Vai pagar outro dia".
ALTER TABLE cliente ADD COLUMN combinado_para DATE;
