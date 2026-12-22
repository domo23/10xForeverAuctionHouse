package com.x10.auction_house.market.provider.umbral;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.x10.auction_house.market.domain.ItemStat;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class UmbralTooltipParserTest {
	private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
	private final ObjectMapper mapper = new ObjectMapper();
	private final UmbralTooltipParser parser = new UmbralTooltipParser(mapper);

	@Test
	void weaponVariantFillsTypedColumnsStatsAndSuffix() throws IOException {
		var v = parser.parse(fixture("weapon-suffix"), "Viking Sword", NOW);

		assertEquals(3186, v.itemId());
		assertEquals(12727, v.bonusId());
		assertEquals("Viking Sword of the Tiger", v.name());
		assertEquals("of the Tiger", v.suffixName());
		assertEquals(2, v.quality());
		assertEquals(30, v.itemLevel());
		assertEquals(25, v.requiredLevel());
		assertEquals(2, v.itemClass());
		assertEquals(7, v.itemSubclass());
		assertEquals(21, v.inventoryType());
		assertEquals("ON_EQUIP", v.binding());
		assertEquals(29, v.weaponMinDamage());
		assertEquals(55, v.weaponMaxDamage());
		assertEquals(new BigDecimal("2.70"), v.weaponSpeed());
		assertEquals(new BigDecimal("15.6"), v.weaponDps());
		assertNull(v.armor());
		assertEquals(List.of(new ItemStat("AGILITY", "Agility", 3), new ItemStat("STRENGTH", "Strength", 3)),
				v.stats());
		assertEquals(NOW, v.fetchedAt());
		assertEquals("Data by Umbral Market", v.attributionText());
		assertEquals("https://umbralmarket.com/forever/item/3186", v.itemUrl());
		assertEquals(10, mapper.readTree(v.tooltipJson()).size());
		assertEquals(4436, mapper.readTree(v.extrasJson()).get("sellPrice").asInt());
		assertFalse(v.extrasJson().contains("price"));
	}

	@Test
	void armorSuffixVariantMergesStatsAndHasNoWeaponFields() throws IOException {
		var v = parser.parse(fixture("armor-suffix"), "Runed Ring", NOW);

		assertEquals(13029, v.bonusId());
		assertEquals("of the Whale", v.suffixName());
		assertEquals(45, v.requiredLevel());
		assertEquals(List.of(new ItemStat("SPELL_POWER", "Spell Power", 7), new ItemStat("SPIRIT", "Spirit", 8),
				new ItemStat("STAMINA", "Stamina", 8)), v.stats());
		assertNull(v.weaponMinDamage());
		assertNull(v.weaponSpeed());
		assertNull(v.weaponDps());
	}

	@Test
	void emptyBkeyIsBaseItemWithoutSuffix() throws IOException {
		var v = parser.parse(fixture("base-weapon"), null, NOW);

		assertEquals(0, v.bonusId());
		assertNull(v.suffixName());
	}

	@Test
	void elementalDamageGoesToExtrasNotToWeaponColumns() throws IOException {
		var v = parser.parse(fixture("elemental-weapon"), null, NOW);

		assertNull(v.weaponMinDamage());
		assertNull(v.weaponMaxDamage());
		assertEquals(new BigDecimal("1.60"), v.weaponSpeed());
		assertEquals(new BigDecimal("13.4"), v.weaponDps());
		var elemental = mapper.readTree(v.extrasJson()).get("elementalDamage").get(0);
		assertEquals("Fire", elemental.get("school").asText());
		assertEquals(15, elemental.get("min").asInt());
		assertEquals(28, elemental.get("max").asInt());
	}

	@Test
	void reagentRecipeKeepsUnparsedLinesInExtras() throws IOException {
		var v = parser.parse(fixture("reagent-recipe"), null, NOW);

		assertEquals(5, v.requiredLevel());
		assertEquals(9, v.itemClass());
		assertTrue(v.stats().isEmpty());
		assertTrue(v.extrasJson().contains("Reagents: Stringy Vulture Meat, Murloc Eye, Goretusk Snout"));
		assertTrue(v.extrasJson().contains("Requires Cooking (75)"));
	}

	@Test
	void missingRequiredLevelStaysNull() throws IOException {
		var v = parser.parse(fixture("no-required-level"), null, NOW);

		assertNull(v.requiredLevel());
		assertEquals(1, v.weaponMinDamage());
	}

	@Test
	void armorAsStatAndAsOwnLineIsStoredOnceInTheColumn() {
		var json = """
				{"id":1169,"bkey":"","name":"Plate","q":3,"icon":"i","meta":{"ilvl":40,"binding":null,"cls":4,"sub":4,"inv":5},
				 "lines":[{"t":"1795 Armor"},{"t":"+74 Armor","c":"g"},{"t":"+9 Stamina","c":"g"},{"t":"+1 Stamina"}]}
				""";

		var v = parser.parse(json, null, NOW);

		assertEquals(1795, v.armor());
		assertEquals(List.of(new ItemStat("STAMINA", "Stamina", 10)), v.stats());
	}

	@Test
	void statOnlyArmorFillsTheColumn() {
		var json = """
				{"id":943,"bkey":"","name":"Staff","q":4,"meta":{"cls":2,"sub":10},"lines":[{"t":"+260 Armor","c":"g"}]}
				""";

		var v = parser.parse(json, null, NOW);

		assertEquals(260, v.armor());
		assertTrue(v.stats().isEmpty());
	}

	@Test
	void tooltipWithoutRequiredFieldsIsRejected() {
		assertThrows(IllegalArgumentException.class, () -> parser.parse("{\"id\":1}", null, NOW));
		assertThrows(IllegalArgumentException.class, () -> parser.parse("not json", null, NOW));
	}

	private static String fixture(String name) throws IOException {
		try (var in = UmbralTooltipParserTest.class.getResourceAsStream("/umbral/" + name + ".json")) {
			return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
		}
	}
}
