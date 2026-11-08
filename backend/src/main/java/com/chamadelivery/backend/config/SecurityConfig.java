package com.chamadelivery.backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth

                        // Interface pública + catálogo de consulta. Escrita continua restrita ao ADMIN.
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/assets/**", "/media/produtos/**", "/favicon.ico", "/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/entrega/zonas", "/pagamentos/configuracao").permitAll()
                        // A autenticação do provedor é validada no controlador via token secreto.
                        .requestMatchers(HttpMethod.POST, "/webhooks/asaas", "/webhooks/mercadopago").permitAll()
                        .requestMatchers(HttpMethod.GET, "/produtos", "/produtos/**", "/categorias", "/categorias/**").permitAll()

                        // Cadastro e login são públicos
                        .requestMatchers(
                                HttpMethod.POST,
                                "/usuarios",
                                "/usuarios/login",
                                "/usuarios/recuperacao/solicitar",
                                "/usuarios/recuperacao/redefinir"
                        ).permitAll()

                        // Somente ADMIN pode criar
                        .requestMatchers(
                                HttpMethod.POST,
                                "/produtos/**",
                                "/categorias/**"
                        ).hasRole("ADMIN")

                        // Somente ADMIN pode editar
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/produtos/**",
                                "/categorias/**"
                        ).hasRole("ADMIN")

                        // Somente ADMIN pode alterar/desativar/estoque
                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/produtos/**",
                                "/categorias/**"
                        ).hasRole("ADMIN")

                        // Exclusão de produtos e categorias é exclusiva do ADMIN.
                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/produtos/**",
                                "/categorias/**"
                        ).hasRole("ADMIN")

                        // O painel pode ser aberto como página, mas a API de administração exige ADMIN.
                        .requestMatchers(HttpMethod.GET, "/admin.html", "/admin-pedidos.html", "/admin-produtos.html", "/admin-motoboys.html", "/admin-frete.html", "/admin-financeiro.html", "/admin-conta.html", "/recuperar-senha.html").permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/notificacoes", "/notificacoes/**").hasRole("CLIENTE")
                        // Motoboy só acessa suas próprias entregas via JWT; não existe cadastro público.
                        .requestMatchers(HttpMethod.GET, "/motoboy.html", "/assets/motoboy.js", "/assets/motoboy.css").permitAll()
                        .requestMatchers("/entregador/**").hasRole("ENTREGADOR")
                        // Compra é uma ação exclusiva de CLIENTE, inclusive via API direta.
                        .requestMatchers(HttpMethod.POST,
                                "/pedidos", "/pedidos/checkout", "/pedidos/checkout-teste",
                                "/pedidos/checkout-mercadopago", "/pedidos/checkout-mercadopago-pix").hasRole("CLIENTE")
                        // Qualquer outra rota exige login
                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt
                                .jwtAuthenticationConverter(jwtAuthenticationConverter())
                        )
                );

        return http.build();
    }

    @Bean
        public PasswordEncoder passwordEncoder(){
        return new BCryptPasswordEncoder();
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {

        JwtGrantedAuthoritiesConverter grantedAuthoritiesConverter =
                new JwtGrantedAuthoritiesConverter();

        grantedAuthoritiesConverter.setAuthoritiesClaimName("role");
        grantedAuthoritiesConverter.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter jwtAuthenticationConverter =
                new JwtAuthenticationConverter();

        jwtAuthenticationConverter.setJwtGrantedAuthoritiesConverter(
                grantedAuthoritiesConverter
        );

        return jwtAuthenticationConverter;
    }



}
