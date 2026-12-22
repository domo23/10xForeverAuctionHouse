package com.x10.auction_house.market.provider.umbral;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.x10.auction_house.market.domain.ItemStat;
import com.x10.auction_house.market.domain.ItemVariantRecord;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Turns an Umbral tooltip response into a storable variant. Umbral's own price fields are ignored. */
@Component
public class UmbralTooltipParser {
	private static final Pattern REQUIRED_LEVEL = Pattern.compile("^Requires Level (\\d+)$");
	private static final Pattern PHYSICAL_DAMAGE = Pattern.compile("^(\\d+) - (\\d+) Damage$");
	private static final Pattern ELEMENTAL_DAMAGE = Pattern.compile("^(\\d+) - (\\d+) (\\S+) Damage$");
	private static final Pattern SPEED = Pattern.compile("^Speed (\\d+(?:\\.\\d+)?)$");
	private static final Pattern DPS = Pattern.compile("^\\((\\d+(?:\\.\\d+)?) damage per second\\)$");
	private static final Pattern AMMO_DPS = Pattern.compile("^Adds (\\d+(?:\\.\\d+)?) damage per second$");
	private static final Pattern ARMOR_LINE = Pattern.compile("^(\\d+) Armor$");
	private static final Pattern STAT = Pattern.compile("^\\+(\\d+) (.+)$");
	private static final Pattern ITEM_LEVEL = Pattern.compile("^Item Level \\d+$");
	private static final Pattern BINDING = Pattern.compile("^Binds when .+$");

	private final ObjectMapper objectMapper;

	public UmbralTooltipParser(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	/**
	 * @param baseName name of the item's base tooltip; when set, the part after it becomes the suffix name
	 */
	public ItemVariantRecord parse(String json, String baseName, Instant fetchedAt) {
		JsonNode root;
		try {
			root = objectMapper.readTree(json);
		} catch (IOException exception) {
			throw new IllegalArgumentException("Malformed Umbral tooltip", exception);
		}
		if (root == null || !root.isObject() || !root.hasNonNull("id") || !root.hasNonNull("name")
				|| !root.hasNonNull("q") || !root.path("meta").hasNonNull("cls") || !root.path("meta").hasNonNull("sub")) {
			throw new IllegalArgumentException("Umbral tooltip misses id, name, q or meta.cls/sub");
		}
		var meta = root.get("meta");
		var lines = root.path("lines");

		Integer requiredLevel = null;
		Integer lineArmor = null;
		Integer statArmor = null;
		Integer minDamage = null;
		Integer maxDamage = null;
		BigDecimal speed = null;
		BigDecimal dps = null;
		BigDecimal ammoDps = null;
		Long sellPrice = null;
		var stats = new LinkedHashMap<String, ItemStat>();
		var elemental = objectMapper.createArrayNode();
		var other = objectMapper.createArrayNode();

		for (var line : lines) {
			var text = line.hasNonNull("t") ? line.get("t").asText().trim() : null;
			if ("money".equals(line.path("k").asText()) && line.hasNonNull("m")) {
				sellPrice = line.get("m").asLong();
				continue;
			}
			if (text == null) {
				continue;
			}
			var m = REQUIRED_LEVEL.matcher(text);
			if (m.matches()) {
				if (requiredLevel == null) requiredLevel = Integer.valueOf(m.group(1));
				continue;
			}
			m = PHYSICAL_DAMAGE.matcher(text);
			if (m.matches()) {
				minDamage = Integer.valueOf(m.group(1));
				maxDamage = Integer.valueOf(m.group(2));
				speed = speedOf(line, speed);
				continue;
			}
			m = ELEMENTAL_DAMAGE.matcher(text);
			if (m.matches()) {
				var damage = elemental.addObject();
				damage.put("school", m.group(3));
				damage.put("min", Integer.parseInt(m.group(1)));
				damage.put("max", Integer.parseInt(m.group(2)));
				speed = speedOf(line, speed);
				continue;
			}
			m = DPS.matcher(text);
			if (m.matches()) {
				dps = new BigDecimal(m.group(1));
				continue;
			}
			m = AMMO_DPS.matcher(text);
			if (m.matches()) {
				ammoDps = new BigDecimal(m.group(1));
				continue;
			}
			m = ARMOR_LINE.matcher(text);
			if (m.matches()) {
				lineArmor = Integer.valueOf(m.group(1));
				continue;
			}
			m = STAT.matcher(text);
			if (m.matches() && !line.has("k")) {
				var label = m.group(2).trim();
				var amount = Integer.parseInt(m.group(1));
				if ("Armor".equals(label)) {
					statArmor = statArmor == null ? amount : statArmor + amount;
				} else {
					var code = codeOf(label);
					var existing = stats.get(code);
					stats.put(code, new ItemStat(code, clip(label, 64),
							existing == null ? amount : existing.value() + amount));
				}
				continue;
			}
			if (ITEM_LEVEL.matcher(text).matches() || BINDING.matcher(text).matches()) {
				continue;
			}
			other.add(line.hasNonNull("r") ? text + " " + line.get("r").asText() : text);
		}

		var extras = objectMapper.createObjectNode();
		if (!elemental.isEmpty()) extras.set("elementalDamage", elemental);
		if (ammoDps != null) extras.put("ammoDps", ammoDps);
		if (sellPrice != null) extras.put("sellPrice", sellPrice);
		if (root.path("teaches").asBoolean(false)) extras.put("teaches", true);
		if (root.has("notes") && !root.get("notes").isEmpty()) extras.set("notes", root.get("notes"));
		if (!other.isEmpty()) extras.set("otherLines", other);

		var name = root.get("name").asText();
		var bkey = root.path("bkey").asText("");
		return new ItemVariantRecord(
				root.get("id").asInt(),
				bkey.isBlank() ? 0 : Integer.parseInt(bkey.trim()),
				suffixOf(name, baseName),
				name,
				root.get("q").asInt(),
				clip(text(root, "icon"), 128),
				integer(meta, "ilvl"),
				requiredLevel,
				meta.get("cls").asInt(),
				meta.get("sub").asInt(),
				integer(meta, "inv"),
				clip(text(meta, "binding"), 16),
				lineArmor != null ? lineArmor : statArmor,
				speed,
				minDamage,
				maxDamage,
				dps,
				root.path("crafted").asBoolean(false),
				clip(text(root, "src"), 16),
				fetchedAt,
				new ArrayList<>(stats.values()),
				lines.isArray() ? lines.toString() : "[]",
				extras.toString(),
				clip(text(root, "credit"), 255),
				clip(text(root, "home"), 1024),
				clip(text(root, "url"), 1024));
	}

	private static BigDecimal speedOf(JsonNode line, BigDecimal current) {
		if (current != null || !line.hasNonNull("r")) return current;
		var m = SPEED.matcher(line.get("r").asText().trim());
		return m.matches() ? new BigDecimal(m.group(1)) : null;
	}

	private static String suffixOf(String name, String baseName) {
		if (baseName == null || name.length() <= baseName.length() + 1 || !name.startsWith(baseName + " ")) {
			return null;
		}
		return clip(name.substring(baseName.length() + 1).trim(), 64);
	}

	private static String codeOf(String label) {
		var code = label.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_").replaceAll("^_+|_+$", "");
		return clip(code, 48);
	}

	private static Integer integer(JsonNode node, String field) {
		return node.hasNonNull(field) ? node.get(field).asInt() : null;
	}

	private static String text(JsonNode node, String field) {
		return node.hasNonNull(field) ? node.get(field).asText() : null;
	}

	private static String clip(String value, int max) {
		return value == null || value.length() <= max ? value : value.substring(0, max);
	}
}
