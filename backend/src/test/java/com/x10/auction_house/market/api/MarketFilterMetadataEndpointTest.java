package com.x10.auction_house.market.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.x10.auction_house.market.domain.MarketFilterDefinitions;
import com.x10.auction_house.market.persistence.ItemCategoryRepository;
import com.x10.auction_house.market.persistence.StatTypeRepository;
import com.x10.auction_house.market.service.MarketFilterMetadataService;
import com.x10.auction_house.market.support.TestPostgres;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "market.polling.probe-interval-ms=3600000")
@AutoConfigureMockMvc
class MarketFilterMetadataEndpointTest {
	@Autowired MockMvc mvc;
	@Autowired ItemCategoryRepository categories;
	@Autowired StatTypeRepository statTypes;
	@Autowired MarketFilterMetadataService service;
	@Autowired JdbcTemplate jdbc;

	@DynamicPropertySource
	static void database(DynamicPropertyRegistry registry) {
		TestPostgres.register(registry);
	}

	@BeforeEach
	void seedRepresentativeStats() {
		seedStat("SPELL_DAMAGE", "Spell Damage");
		seedStat("SPELL_POWER", "Spell Power");
		seedStat("STRENGTH", "Strength");
		seedStat("NEW_DYNAMIC_STAT", "New Dynamic Stat");
	}

	@Test
	void exposesStableBackendOwnedOptionsWithoutAMarketSnapshot() throws Exception {
		var response = mvc.perform(get("/api/market/filters/metadata"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.categories[?(@ == 'Chest Cloth')]").value(hasItem("Chest Cloth")))
				.andExpect(jsonPath("$.materials[?(@.code == 'CLOTH')].label").value(hasItem("Cloth")))
				.andExpect(jsonPath("$.bindTypes[?(@.code == 'BIND_ON_EQUIP')].label")
						.value(hasItem("Bind on Equip")))
				.andExpect(jsonPath("$.qualities[?(@.code == 'RARE')].label").value(hasItem("Rare")))
				.andExpect(jsonPath("$.stats[?(@.code == 'SPELL_POWER')].label").value(hasItem("Spell Power")))
				.andExpect(jsonPath("$.stats[?(@.code == 'STRENGTH')].label").value(hasItem("Strength")))
				.andReturn().getResponse().getContentAsString();

		assertThat(response).doesNotContain("database_value");
	}

	@Test
	void resolvesCanonicalMaterialsStatsAndOverlappingChestCategories() {
		assertThat(MarketFilterDefinitions.materialFor(4, 1))
				.contains(MarketFilterDefinitions.Material.CLOTH);
		assertThat(MarketFilterDefinitions.materialFor(4, 2))
				.contains(MarketFilterDefinitions.Material.LEATHER);
		assertThat(MarketFilterDefinitions.materialFor(4, 3))
				.contains(MarketFilterDefinitions.Material.MAIL);
		assertThat(MarketFilterDefinitions.materialFor(4, 4))
				.contains(MarketFilterDefinitions.Material.PLATE);
		assertThat(MarketFilterDefinitions.materialFor(4, 6)).isEmpty();

		assertThat(MarketFilterDefinitions.normalizeStatCode("SPELL_POWER")).isEqualTo("SPELL_POWER");
		assertThat(MarketFilterDefinitions.normalizeStatCode("SPELL_DAMAGE")).isEqualTo("SPELL_POWER");
		assertThat(MarketFilterDefinitions.normalizeStatCode("STRENGTH")).isEqualTo("STRENGTH");
		assertThat(MarketFilterDefinitions.BindType.BIND_ON_EQUIP.getRawValue()).isEqualTo("ON_EQUIP");
		assertThat(MarketFilterDefinitions.bindTypeForRawValue("ON_EQUIP"))
				.contains(MarketFilterDefinitions.BindType.BIND_ON_EQUIP);
		assertThat(MarketFilterDefinitions.Quality.RARE.getRawValue()).isEqualTo(3);
		assertThat(MarketFilterDefinitions.qualityForRawValue(3))
				.contains(MarketFilterDefinitions.Quality.RARE);

		assertThat(categories.findLabels((short) 4, (short) 1, (short) 5))
				.containsExactly("Chest Cloth");
		assertThat(categories.findLabels((short) 4, (short) 1, (short) 20))
				.containsExactly("Chest Cloth");
		assertThat(categories.findDistinctLabelsOrderByLabel().stream().filter("Chest Cloth"::equals).count())
				.isEqualTo(1);
		assertThat(statTypes.findAllByOrderByCodeAsc()).extracting(entity -> entity.getCode())
				.contains("NEW_DYNAMIC_STAT", "SPELL_DAMAGE", "SPELL_POWER", "STRENGTH");
	}

	@Test
	void dynamicallyDiscoveredStatsAreExposedAndAliasesAreDeduplicated() {
		var stats = service.getMetadata().stats();

		assertThat(stats)
				.extracting(option -> option.code())
				.contains("NEW_DYNAMIC_STAT", "SPELL_POWER", "STRENGTH");
		assertThat(stats)
				.filteredOn(option -> option.code().equals("SPELL_POWER"))
				.isEqualTo(List.of(new MarketFilterMetadataResponse.Option("SPELL_POWER", "Spell Power")));
	}

	@Test
	void metadataRouteIsPublicWhileUnrelatedApiRoutesRemainProtected() throws Exception {
		mvc.perform(get("/api/market/filters/metadata")).andExpect(status().isOk());
		mvc.perform(get("/api/market/other")).andExpect(status().isUnauthorized());
	}

	private void seedStat(String code, String label) {
		jdbc.update("""
				INSERT INTO stat_types (id, code, label)
				SELECT COALESCE(MAX(id), 0) + 1, ?, ? FROM stat_types
				ON CONFLICT (code) DO NOTHING
				""", code, label);
	}
}
