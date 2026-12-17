package com.x10.auction_house.market.support;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import org.springframework.test.context.DynamicPropertyRegistry;

/** One embedded PostgreSQL per test JVM, shared by all Spring contexts. */
public final class TestPostgres {
	private static final EmbeddedPostgres POSTGRES = start();

	private TestPostgres() {
	}

	private static EmbeddedPostgres start() {
		try {
			EmbeddedPostgres postgres = EmbeddedPostgres.start();
			Runtime.getRuntime().addShutdownHook(new Thread(() -> {
				try {
					postgres.close();
				} catch (IOException ignored) {
				}
			}));
			return postgres;
		} catch (IOException exception) {
			throw new IllegalStateException("Could not start embedded PostgreSQL", exception);
		}
	}

	public static void register(DynamicPropertyRegistry registry) {
		String url = POSTGRES.getJdbcUrl("postgres", "postgres");
		registry.add("spring.datasource.url", () -> url);
		registry.add("spring.datasource.username", () -> "postgres");
		registry.add("spring.datasource.password", () -> "postgres");
		registry.add("spring.flyway.url", () -> url);
		registry.add("spring.flyway.user", () -> "postgres");
		registry.add("spring.flyway.password", () -> "postgres");
	}
}
