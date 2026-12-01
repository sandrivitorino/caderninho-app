package br.com.caderninho.seguranca;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices.RememberMeTokenAlgorithm;

/**
 * Quem pode entrar e onde.
 * - Conta do açougue (role USUARIO) e conta do administrador (roles USUARIO e ADMIN).
 * - Login por formulário próprio, com "lembrar de mim" por 90 dias e limite de tentativas por IP.
 * - /admin/** só para ADMIN; arquivos estáticos e o extrato público (/e/**) sem login.
 */
@Configuration
public class SegurancaConfig {

    private static final Duration VALIDADE_LEMBRAR = Duration.ofDays(90);

    @Bean
    public PasswordEncoder codificadorSenha() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService usuarios(
            PasswordEncoder codificador,
            @Value("${caderninho.usuario}") String usuario,
            @Value("${caderninho.senha}") String senha,
            @Value("${caderninho.admin-usuario}") String adminUsuario,
            @Value("${caderninho.admin-senha}") String adminSenha) {
        return new InMemoryUserDetailsManager(
                User.withUsername(usuario).password(codificador.encode(senha)).roles("USUARIO").build(),
                User.withUsername(adminUsuario).password(codificador.encode(adminSenha)).roles("USUARIO", "ADMIN").build());
    }

    @Bean
    public TokenBasedRememberMeServices lembrarDeMim(
            UserDetailsService usuarios, @Value("${caderninho.remember-key}") String chave) {
        TokenBasedRememberMeServices servico =
                new TokenBasedRememberMeServices(chave, usuarios, RememberMeTokenAlgorithm.SHA256);
        servico.setTokenValiditySeconds((int) VALIDADE_LEMBRAR.toSeconds());
        return servico;
    }

    @Bean
    public SecurityFilterChain filtros(HttpSecurity http, TokenBasedRememberMeServices lembrarDeMim,
                                       TentativasLogin tentativas) throws Exception {
        http
            .authorizeHttpRequests(regras -> regras
                .requestMatchers("/login", "/css/**", "/js/**", "/icones/**", "/fontes/**", "/manifest.json", "/sw.js", "/e/**", "/error")
                    .permitAll()
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .addFilterBefore(new BloqueioLoginFilter(tentativas), UsernamePasswordAuthenticationFilter.class)
            .formLogin(login -> login
                .loginPage("/login")
                .successHandler(aoAcertar(tentativas))
                .failureHandler(aoErrar(tentativas))
                .permitAll())
            .rememberMe(lembrar -> lembrar.rememberMeServices(lembrarDeMim))
            .logout(sair -> sair.logoutSuccessUrl("/login?saiu"));
        return http.build();
    }

    private static AuthenticationSuccessHandler aoAcertar(TentativasLogin tentativas) {
        SimpleUrlAuthenticationSuccessHandler paraInicio = new SimpleUrlAuthenticationSuccessHandler("/");
        paraInicio.setAlwaysUseDefaultTargetUrl(true);
        return (request, response, autenticacao) -> {
            tentativas.acertou(request.getRemoteAddr());
            paraInicio.onAuthenticationSuccess(request, response, autenticacao);
        };
    }

    private static AuthenticationFailureHandler aoErrar(TentativasLogin tentativas) {
        SimpleUrlAuthenticationFailureHandler paraLogin = new SimpleUrlAuthenticationFailureHandler("/login?error");
        return (request, response, erro) -> {
            tentativas.falhou(request.getRemoteAddr());
            paraLogin.onAuthenticationFailure(request, response, erro);
        };
    }
}
