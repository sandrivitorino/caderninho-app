package br.com.caderninho;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

/**
 * Simula a produção: perfil "prod" com as variáveis de ambiente que o DEPLOY.md lista,
 * mas apontando o banco para um H2 em memória.
 */
class PerfilProdTest {

    /** As variáveis que o servidor de produção precisa ter (ver DEPLOY.md). */
    private static Map<String, Object> variaveisDeProducao() {
        Map<String, Object> v = new HashMap<>();
        v.put("DATABASE_URL", "jdbc:h2:mem:prod-simulado;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        v.put("DATABASE_USERNAME", "sa");
        v.put("DATABASE_PASSWORD", "");
        v.put("CADERNINHO_USUARIO", "acougue");
        v.put("CADERNINHO_SENHA", "senha-forte-da-loja");
        v.put("CADERNINHO_ADMIN_USUARIO", "dono-do-sistema");
        v.put("CADERNINHO_ADMIN_SENHA", "senha-forte-do-admin");
        v.put("CADERNINHO_REMEMBER_KEY", "chave-longa-e-aleatoria");
        v.put("VAPID_PUBLIC_KEY", "chave-publica");
        v.put("VAPID_PRIVATE_KEY", "chave-privada");
        v.put("VAPID_SUBJECT", "mailto:admin@exemplo.com");
        return v;
    }

    private static ConfigurableApplicationContext subir(Map<String, Object> variaveis) {
        return new SpringApplicationBuilder(CaderninhoApplication.class)
                .profiles("prod")
                .properties(variaveis)
                .properties("PORT=0", "caderninho.agendamento.ativo=false")
                .run();
    }

    @Test
    void contextoSobeComPerfilProdSimulado() throws Exception {
        try (ConfigurableApplicationContext contexto = subir(variaveisDeProducao())) {
            Environment env = contexto.getEnvironment();
            assertThat(env.getActiveProfiles()).containsExactly("prod");
            assertThat(env.getProperty("caderninho.vapid.public-key")).isEqualTo("chave-publica");
            assertThat(env.getProperty("server.forward-headers-strategy")).isEqualTo("framework");
            // A hospedagem informa a porta na variável PORT.
            assertThat(env.getProperty("server.port")).isEqualTo("0");
            // Em produção o acesso é sempre por HTTPS: o cookie de sessão só pode viajar criptografado.
            assertThat(env.getProperty("server.servlet.session.cookie.secure")).isEqualTo("true");

            // Os usuários vêm das variáveis, e não os padrões de desenvolvimento (mae/mae123).
            MockMvc mvc = MockMvcBuilders.webAppContextSetup((WebApplicationContext) contexto).apply(springSecurity()).build();
            mvc.perform(formLogin().user("acougue").password("senha-forte-da-loja"))
                    .andExpect(authenticated().withUsername("acougue"));
            mvc.perform(formLogin().user("mae").password("mae123"))
                    .andExpect(org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated());
        }
    }

    @Test
    void enderecoDoBancoMontadoPorPartesQuandoNaoHaDatabaseUrl() throws Exception {
        StandardEnvironment env = ambienteDeProducao(Map.of(
                "DATABASE_HOST", "dpg-exemplo", "DATABASE_PORT", "6543", "DATABASE_NAME", "caderninho"));

        assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://dpg-exemplo:6543/caderninho");
    }

    @Test
    void databaseUrlTemPrioridadeSobreAsPartes() throws Exception {
        StandardEnvironment env = ambienteDeProducao(Map.of(
                "DATABASE_URL", "jdbc:postgresql://outro:5432/banco", "DATABASE_HOST", "dpg-exemplo", "DATABASE_NAME", "x"));

        assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://outro:5432/banco");
    }

    @Test
    void portaDoBancoPadrao5432() throws Exception {
        StandardEnvironment env = ambienteDeProducao(Map.of("DATABASE_HOST", "dpg-exemplo", "DATABASE_NAME", "caderninho"));

        assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://dpg-exemplo:5432/caderninho");
    }

    /** Lê o application-prod.yml com as variáveis dadas, sem subir a aplicação nem conectar no banco. */
    private static StandardEnvironment ambienteDeProducao(Map<String, Object> variaveis) throws IOException {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("variaveis", variaveis));
        new YamlPropertySourceLoader().load("prod", new ClassPathResource("application-prod.yml"))
                .forEach(env.getPropertySources()::addLast);
        return env;
    }

    @Test
    void semSenhaNaoSobe() {
        Map<String, Object> incompleto = variaveisDeProducao();
        incompleto.remove("CADERNINHO_SENHA");

        assertThatThrownBy(() -> subir(incompleto).close())
                .hasStackTraceContaining("CADERNINHO_SENHA");
    }

    @Test
    void semChavesDePushNaoSobe() {
        Map<String, Object> incompleto = variaveisDeProducao();
        incompleto.remove("VAPID_PRIVATE_KEY");

        assertThatThrownBy(() -> subir(incompleto).close())
                .hasStackTraceContaining("VAPID_PRIVATE_KEY");
    }
}
