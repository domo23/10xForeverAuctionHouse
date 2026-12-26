package com.x10.auction_house;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http
			.csrf(csrf -> csrf.disable())
			.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> auth
				.requestMatchers(HttpMethod.GET, "/api/market/snapshots", "/api/market/items",
					"/api/market/filters/metadata").permitAll()
				.requestMatchers("/api/**", "/ws/**").authenticated()
				.requestMatchers(HttpMethod.GET, "/actuator/health/**", "/actuator/info").permitAll()
				.anyRequest().permitAll())
			.oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()));
		return http.build();
	}
}