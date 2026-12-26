package com.x10.auction_house.market.domain;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

public final class MarketFilterDefinitions {
	private static final List<Option> BIND_TYPE_OPTIONS = Arrays.stream(BindType.values())
			.map(BindType::option).toList();
	private static final List<Option> QUALITY_OPTIONS = Arrays.stream(Quality.values())
			.map(Quality::option).toList();
	private static final List<Option> MATERIAL_OPTIONS = Arrays.stream(Material.values())
			.map(Material::option).toList();

	private MarketFilterDefinitions() {
	}

	public static List<Option> bindTypeOptions() {
		return BIND_TYPE_OPTIONS;
	}

	public static List<Option> qualityOptions() {
		return QUALITY_OPTIONS;
	}

	public static List<Option> materialOptions() {
		return MATERIAL_OPTIONS;
	}

	public static Optional<BindType> bindTypeForCode(String code) {
		return enumForCode(BindType.values(), code, BindType::getCode);
	}

	public static Optional<BindType> bindTypeForRawValue(String rawValue) {
		return Arrays.stream(BindType.values())
				.filter(bindType -> Objects.equals(bindType.rawValue, rawValue))
				.findFirst();
	}

	public static Optional<Quality> qualityForCode(String code) {
		return enumForCode(Quality.values(), code, Quality::getCode);
	}

	public static Optional<Quality> qualityForRawValue(int rawValue) {
		return Arrays.stream(Quality.values())
				.filter(quality -> quality.rawValue == rawValue)
				.findFirst();
	}

	public static Optional<Material> materialForCode(String code) {
		return enumForCode(Material.values(), code, Material::getCode);
	}

	public static Optional<Material> materialFor(int itemClass, int itemSubclass) {
		return Arrays.stream(MaterialMapping.values())
				.filter(mapping -> mapping.itemClass == itemClass && mapping.itemSubclass == itemSubclass)
				.map(MaterialMapping::getMaterial)
				.findFirst();
	}

	public static String normalizeStatCode(String code) {
		if (code == null) return null;
		var normalized = code.trim().toUpperCase(Locale.ROOT);
		return Arrays.stream(StatAlias.values())
				.filter(alias -> alias.code.equals(normalized))
				.map(StatAlias::getCanonicalCode)
				.findFirst()
				.orElse(normalized);
	}

	public static String normalizeStatCodeLabel(String code, String label) {
		if (code == null) return label;
		var normalized = code.trim().toUpperCase(Locale.ROOT);
		return Arrays.stream(StatAlias.values())
				.filter(alias -> alias.code.equals(normalized))
				.map(StatAlias::getCanonicalLabel)
				.findFirst()
				.orElse(label);
	}

	public static List<ItemStat> normalizeStats(List<ItemStat> stats) {
		var merged = new LinkedHashMap<String, ItemStat>();
		for (var stat : stats) {
			var normalizedCode = normalizeStatCode(stat.code());
			var normalizedLabel = normalizeStatCodeLabel(stat.code(), stat.label());
			merged.merge(normalizedCode, new ItemStat(normalizedCode, normalizedLabel, stat.value()),
					(left, right) -> new ItemStat(normalizedCode,
							chooseStatLabel(left.label(), right.label()),
							Math.addExact(left.value(), right.value())));
		}
		return List.copyOf(merged.values());
	}

	private static String chooseStatLabel(String left, String right) {
		return left != null && !left.isBlank() ? left : right;
	}

	private static <T> Optional<T> enumForCode(T[] values, String code, CodeAccessor<T> accessor) {
		if (code == null) return Optional.empty();
		return Arrays.stream(values)
				.filter(value -> accessor.code(value).equals(code.trim().toUpperCase(Locale.ROOT)))
				.findFirst();
	}

	@FunctionalInterface
	private interface CodeAccessor<T> {
		String code(T value);
	}

	public record Option(String code, String label) {
	}

	@Getter
	@RequiredArgsConstructor
	public enum BindType {
		UNBOUND("UNBOUND", "Unbound", null),
		BIND_ON_EQUIP("BIND_ON_EQUIP", "Bind on Equip", "ON_EQUIP"),
		BIND_ON_PICKUP("BIND_ON_PICKUP", "Bind on Pickup", "ON_PICKUP"),
		BIND_ON_ACQUIRE("BIND_ON_ACQUIRE", "Bind on Acquire", "ON_ACQUIRE"),
		BIND_TO_ACCOUNT("BIND_TO_ACCOUNT", "Bind to Account", "BIND_TO_ACCOUNT"),
		QUEST_ITEM("QUEST_ITEM", "Quest Item", "QUEST");

		private final String code;
		private final String label;
		private final String rawValue;

		public Option option() {
			return new Option(code, label);
		}
	}

	@Getter
	@RequiredArgsConstructor
	public enum Quality {
		POOR("POOR", "Poor", 0),
		COMMON("COMMON", "Common", 1),
		UNCOMMON("UNCOMMON", "Uncommon", 2),
		RARE("RARE", "Rare", 3),
		EPIC("EPIC", "Epic", 4),
		LEGENDARY("LEGENDARY", "Legendary", 5),
		ARTIFACT("ARTIFACT", "Artifact", 6),
		HEIRLOOM("HEIRLOOM", "Heirloom", 7);

		private final String code;
		private final String label;
		private final int rawValue;

		public Option option() {
			return new Option(code, label);
		}
	}

	@Getter
	@RequiredArgsConstructor
	public enum Material {
		CLOTH("CLOTH", "Cloth"),
		LEATHER("LEATHER", "Leather"),
		MAIL("MAIL", "Mail"),
		PLATE("PLATE", "Plate");

		private final String code;
		private final String label;

		public Option option() {
			return new Option(code, label);
		}
	}

	@Getter
	@RequiredArgsConstructor
	public enum MaterialMapping {
		CLOTH_ARMOR(4, 1, Material.CLOTH),
		LEATHER_ARMOR(4, 2, Material.LEATHER),
		MAIL_ARMOR(4, 3, Material.MAIL),
		PLATE_ARMOR(4, 4, Material.PLATE);

		private final int itemClass;
		private final int itemSubclass;
		private final Material material;

	}

	@Getter
	@RequiredArgsConstructor
	public enum StatAlias {
		SPELL_DAMAGE("SPELL_DAMAGE", "SPELL_POWER", "Spell Power");

		private final String code;
		private final String canonicalCode;
		private final String canonicalLabel;

	}
}
