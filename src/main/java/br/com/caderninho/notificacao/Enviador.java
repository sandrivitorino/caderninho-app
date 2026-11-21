package br.com.caderninho.notificacao;

/**
 * Manda uma notificação para todos os celulares inscritos.
 * É uma interface para os testes poderem trocar o envio de verdade por um "falso".
 */
public interface Enviador {

    void enviarParaTodos(Notificacao notificacao);
}
