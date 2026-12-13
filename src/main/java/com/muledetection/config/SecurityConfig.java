package com.muledetection.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import java.time.Clock;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// We check access on the server. Hiding a button in the browser alone would still leave the report URL open.
@Configuration
@RestController
public class SecurityConfig {
    @Bean
    Clock loginClock() {
        return Clock.systemUTC();
    }

    // Keep mail I/O off the request thread. Limit the queue so a busy server cannot
    // build up an unlimited backlog of emails that will arrive after their codes expire.
    @Bean
    ThreadPoolTaskExecutor loginMailExecutor() {
        var pool = new ThreadPoolTaskExecutor();
        pool.setCorePoolSize(2);
        pool.setMaxPoolSize(2);
        pool.setQueueCapacity(16);
        pool.setThreadNamePrefix("login-mail-");
        return pool;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
            // People need the public pages and their styling before they sign in. Everything else, including
            // the workspace and saved investigations, requires a signed-in session.
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/index.html", "/login.html", "/csrf", "/auth/code", "/healthz",
                    "/css/public.css", "/js/public.js", "/error").permitAll()
                .anyRequest().authenticated())
            // A visitor can follow a redirect to sign in. JavaScript expecting JSON needs a 401 response
            // instead, or it could try to read the sign-in page as account data.
            .exceptionHandling(errors -> errors
                .defaultAuthenticationEntryPointFor(
                    new org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint("/login.html"),
                    new AntPathRequestMatcher("/workspace.html"))
                .defaultAuthenticationEntryPointFor(
                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED), new AntPathRequestMatcher("/api/**")))
            .formLogin(form -> form.loginPage("/login.html").loginProcessingUrl("/login")
                .usernameParameter("email").passwordParameter("code")
                .successHandler((request, response, auth) -> response.setStatus(204))
                .failureHandler((request, response, error) -> response.setStatus(401)).permitAll())
            .logout(logout -> logout.logoutSuccessUrl("/"))
            .build();
    }

    // The browser sends this token back with changes such as an upload or rename. Spring checks it
    // so a form on another site cannot rely on the session cookie alone.
    @GetMapping("/csrf")
    public CsrfToken csrf(CsrfToken token) {
        return token;
    }
}
