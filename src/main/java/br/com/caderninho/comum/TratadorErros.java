package br.com.caderninho.comum;

import java.util.NoSuchElementException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Erros comuns a todas as telas. */
@ControllerAdvice
public class TratadorErros {

    /** Cliente, venda ou pagamento que não existe (ou foi excluído): página "não encontrado" com 404. */
    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String naoEncontrado() {
        return "nao-encontrado";
    }
}
