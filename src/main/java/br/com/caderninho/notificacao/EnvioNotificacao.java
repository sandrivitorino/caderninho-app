package br.com.caderninho.notificacao;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDate;

/** Registro de que a notificação de um tipo já foi enviada num dia (para não repetir). */
@Entity
public class EnvioNotificacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String tipo;
    private LocalDate data;

    protected EnvioNotificacao() {
    }

    public EnvioNotificacao(String tipo, LocalDate data) {
        this.tipo = tipo;
        this.data = data;
    }

    public Long getId() { return id; }
    public String getTipo() { return tipo; }
    public LocalDate getData() { return data; }
}
