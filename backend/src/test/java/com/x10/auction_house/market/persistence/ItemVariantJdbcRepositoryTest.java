package com.x10.auction_house.market.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.x10.auction_house.market.domain.ItemStat;
import com.x10.auction_house.market.domain.ItemVariantRecord;
import com.x10.auction_house.market.domain.UmbralFetchStatus;
import com.x10.auction_house.market.domain.VariantKey;
import com.x10.auction_house.market.support.FakeProviderConfiguration;
import com.x10.auction_house.market.support.TestPostgres;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(properties = "market.polling.probe-interval-ms=3600000")
@Import(FakeProviderConfiguration.class)
class ItemVariantJdbcRepositoryTest {
	private static final VariantKey KEY = new VariantKey(862, 13029);

	@Autowired ItemVariantJdbcRepository repository;
	@Autowired JdbcTemplate jdbc;

	@DynamicPropertySource
	static void database(DynamicPropertyRegistry registry) {
		TestPostgres.register(registry);
	}

	@BeforeEach
	void clean() {
		jdbc.update("DELETE FROM item_variants");
		jdbc.update("DELETE FROM umbral_fetch_state");
	}

	@Test
	void secondUpsertReplacesVariantAndStatsWithoutDuplicates() {
		repository.upsertVariant(variant("Viking Sword of the Tiger", List.of(
				new ItemStat("STAMINA", "Stamina", 5), new ItemStat("AGILITY", "Agility", 7))));
		repository.upsertVariant(variant("Viking Sword of the Bear", List.of(
				new ItemStat("STAMINA", "Stamina", 9))));

		assertEquals(1, count("item_variants"));
		assertEquals(1, count("item_variant_details"));
		assertEquals(1, count("item_variant_stats"));

		var view = repository.findVariants(List.of(KEY, new VariantKey(1, 0))).get(KEY);
		assertEquals("Viking Sword of the Bear", view.name());
		assertEquals(List.of(new ItemStat("STAMINA", "Stamina", 9)), view.stats());
		assertEquals("Two-Hand Sword", view.categoryLabel());
		assertEquals(1, repository.findVariants(List.of(KEY, new VariantKey(1, 0))).size());
	}

	@Test
	void unseenCategoryHasNoLabel() {
		repository.upsertVariant(variant("Odd", List.of(), 99));

		assertNull(repository.findVariants(List.of(KEY)).get(KEY).categoryLabel());
	}

	@Test
	void normalizesStatAliasesOnWriteAndRead() {
		repository.upsertVariant(variant("Spell Weapon",
				List.of(new ItemStat("SPELL_DAMAGE", "Spell Damage", 4))));

		var view = repository.findVariants(List.of(KEY)).get(KEY);

		assertEquals(List.of(new ItemStat("SPELL_POWER", "Spell Power", 4)), view.stats());
	}

	@Test
	void recordStateIsIdempotentAndUpdatesStatus() {
		repository.recordState(862, 13029, UmbralFetchStatus.FAILED, 429);
		repository.recordState(862, 13029, UmbralFetchStatus.RESOLVED, 200);
		repository.recordState(862, 0, UmbralFetchStatus.NOT_A_VARIANT, null);

		assertEquals(2, count("umbral_fetch_state"));
		assertEquals("RESOLVED", jdbc.queryForObject(
				"SELECT status FROM umbral_fetch_state WHERE item_id = 862 AND bonus_id = 13029", String.class));
		assertTrue(jdbc.queryForObject(
				"SELECT http_status FROM umbral_fetch_state WHERE item_id = 862 AND bonus_id = 13029",
				Integer.class) == 200);
	}

	private int count(String table) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
	}

	private static ItemVariantRecord variant(String name, List<ItemStat> stats) {
		return variant(name, stats, 17);
	}

	private static ItemVariantRecord variant(String name, List<ItemStat> stats, int inventoryType) {
		return new ItemVariantRecord(KEY.itemId(), KEY.bonusId(), "of the Tiger", name, 2, "inv_sword_01", 20, 15,
				2, 8, inventoryType, "BoE", null, new BigDecimal("3.50"), 20, 30, new BigDecimal("7.10"), false,
				"api", Instant.parse("2026-01-01T00:00:00Z"), stats, "[{\"t\":\"Item Level 20\"}]", "{}",
				"Data by Umbral Market", "https://umbralmarket.com/forever",
				"https://umbralmarket.com/forever/item/862");
	}
}
