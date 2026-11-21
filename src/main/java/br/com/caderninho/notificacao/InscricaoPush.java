package br.com.caderninho.notificacao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import java.time.Instant;

/** Um celular que ativou as notificações (dados que o navegador fornece na inscrição). */
@Entity
public class InscricaoPush {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Endereço do serviço de push do navegador (ex.: Google) para este celular. */
    @Column(columnDefinition = "TEXT")
    private String endpoint;

    /** Chaves de criptografia: só o celular consegue ler a mensagem. */
    private String p256dh;
    private String auth;

    private Instant criadoEm;

    protected InscricaoPush() {
    }

    public InscricaoPush(String endpoint, String p256dh, String auth) {
        this.endpoint = endpoint;
        this.p256dh = p256dh;
        this.auth = auth;
    }

    @PrePersist
    void antesDeSalvar() {
        if (criadoEm == null) {
            criadoEm = Instant.now();
        }
    }

    public void atualizarChaves(String p256dh, String auth) {
        this.p256dh = p256dh;
        this.auth = auth;
    }

    public Long getId() { return id; }
    public String getEndpoint() { return endpoint; }
    public String getP256dh() { return p256dh; }
    public String getAuth() { return auth; }
    public Instant getCriadoEm() { return criadoEm; }
}
