-- Os avisos agora saem em horários fixos (6h, 10h, 14h, 18h e 22h): a hora configurável deixou de existir.
ALTER TABLE configuracao DROP COLUMN hora_notificacao;
