package item;

import player.AttackMode;
import player.Equipment;
import player.EquipmentSlot;
import player.StatType;
import resource.ResourceLoader;
import weapon.ChargeableWeapon;
import weapon.MeleeWeapon;
import weapon.RangedWeapon;
import weapon.Weapon;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Loads item definitions from the section-based {@code config/items.txt} file.
 * Each section becomes an {@link EquipmentItem}, {@link HealItem}, or
 * {@link BagItem}, with its description and icon path retained in
 * {@link ItemInfo}.
 */
public final class ItemConfigLoader {

    /** Default location of the item definitions file. */
    public static final String DEFAULT_CONFIG_PATH = "config/items.txt";

    private ItemConfigLoader() {
    }

    /**
     * Loads every configured item, keyed by its section identifier.
     *
     * @return items in the order in which they appear in the configuration
     * @throws IOException if the file cannot be read or contains an invalid definition
     */
    public static Map<String, Item> load() throws IOException {
        return load(DEFAULT_CONFIG_PATH);
    }

    /**
     * Loads every configured item from the supplied asset path.
     *
     * @param path classpath or filesystem path to the configuration
     * @return items keyed by their section identifiers
     * @throws IOException if the file cannot be read or contains an invalid definition
     */
    public static Map<String, Item> load(String path) throws IOException {
        Map<String, Item> items = new LinkedHashMap<>();
        Map<String, String> fields = null;
        String id = null;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                ResourceLoader.open(path), StandardCharsets.UTF_8))) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                String value = line.strip();
                if (value.isEmpty() || value.startsWith("#")) {
                    continue;
                }
                if (value.startsWith("[") && value.endsWith("]")) {
                    if (fields != null) {
                        addDefinition(items, id, fields, path, lineNumber);
                    }
                    id = value.substring(1, value.length() - 1).strip();
                    if (id.isEmpty() || items.containsKey(id)) {
                        throw invalid(path, lineNumber, "empty or duplicate item identifier: " + id);
                    }
                    fields = new LinkedHashMap<>();
                    continue;
                }
                if (fields == null) {
                    throw invalid(path, lineNumber, "property appears before an item section");
                }
                int separator = value.indexOf(':');
                if (separator <= 0) {
                    throw invalid(path, lineNumber, "expected key: value");
                }
                String key = value.substring(0, separator).strip().toLowerCase(Locale.ROOT);
                String fieldValue = value.substring(separator + 1).strip();
                if (fields.putIfAbsent(key, fieldValue) != null) {
                    throw invalid(path, lineNumber, "duplicate property: " + key);
                }
            }
            if (fields != null) {
                addDefinition(items, id, fields, path, lineNumber);
            }
        }
        if (items.isEmpty()) {
            throw new IOException("No item definitions found in " + path);
        }
        return Map.copyOf(items);
    }

    /**
     * Converts one parsed section into the matching runtime item type.
     *
     * @param items destination item map
     * @param id section identifier
     * @param fields parsed properties
     * @param path source configuration path
     * @param lineNumber line used for diagnostics
     * @throws IOException if required properties or values are invalid
     */
    private static void addDefinition(Map<String, Item> items, String id,
                                      Map<String, String> fields, String path, int lineNumber)
            throws IOException {
        try {
            String name = required(fields, "name");
            String description = fields.getOrDefault("description", "");
            String iconPath = fields.getOrDefault("icon", "").replace('\\', '/');
            String animationPath = fields.getOrDefault("animation", "").replace('\\', '/');
            ItemInfo info = new ItemInfo(description, iconPath, animationPath);            String category = required(fields, "category").toLowerCase(Locale.ROOT);
            Item item = switch (category) {
                case "weapon" -> equipment(name, info, EquipmentSlot.MAIN_HAND, fields);
                case "armor" -> equipment(name, info,
                        EquipmentSlot.valueOf(required(fields, "slot").toUpperCase(Locale.ROOT)), fields);
                case "consumable" -> new HealItem(name, info, integer(fields, "heal"));
                case "bag" -> new BagItem(name, info, integer(fields, "slots"));
                default -> throw new IllegalArgumentException("unsupported category: " + category);
            };
            items.put(id, item);
        } catch (IllegalArgumentException exception) {
            throw invalid(path, lineNumber, "item '" + id + "': " + exception.getMessage(), exception);
        }
    }

    /**
     * Builds equipment and translates configuration multipliers into additive bonuses.
     *
     * @param name item name
     * @param info display information
     * @param slot equipment slot
     * @param fields parsed properties
     * @return configured equipment item
     */
    private static EquipmentItem equipment(String name, ItemInfo info, EquipmentSlot slot,
                                            Map<String, String> fields) {
        Map<StatType, Double> bonuses = new EnumMap<>(StatType.class);
        putIfPresent(bonuses, StatType.FLAT_DAMAGE, fields, "dmg", false);
        putIfPresent(bonuses, StatType.DAMAGE, fields, "attk", true);
        putIfPresent(bonuses, StatType.DAMAGE_REDUCTION, fields, "dmg_reduction", false);
        putIfPresent(bonuses, StatType.MAX_HEALTH, fields, "max_hp", true);
        putIfPresent(bonuses, StatType.MOVE_SPEED, fields, "move_speed", true);
        putIfPresent(bonuses, StatType.DAMAGE, fields, "attk", true);
        putIfPresent(bonuses, StatType.CRIT_CHANCE, fields, "crit_chance", false); // additive
        putIfPresent(bonuses, StatType.BOUNCE, fields, "bounce", false); // additive
        AttackMode mode = AttackMode.valueOf(fields.getOrDefault("attack_mode", "ranged")
                .toUpperCase(Locale.ROOT));
        Weapon weapon = null;
        if (slot == EquipmentSlot.MAIN_HAND) {
            String type = fields.getOrDefault("weapon_type", mode == AttackMode.MELEE ? "melee" : "ranged")
                    .toLowerCase(Locale.ROOT);
            weapon = switch (type) {
                case "melee" -> new MeleeWeapon();
                case "ranged" -> new RangedWeapon();
                case "chargeable_melee" -> new ChargeableWeapon(
                        decimal(fields, "charge_time"), integer(fields, "charged_dmg"));
                default -> throw new IllegalArgumentException("unsupported weapon_type: " + type);
            };
        }
        return new EquipmentItem(new Equipment(name, slot, mode, bonuses, weapon), info);
    }

    /**
     * Reads a required decimal property and rejects non-finite or negative values.
     *
     * @param fields parsed properties
     * @param key property name
     * @return configured decimal
     */
    private static double decimal(Map<String, String> fields, String key) {
        double value = Double.parseDouble(required(fields, key));
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(key + " must be a finite non-negative number");
        }
        return value;
    }

    /**
     * Reads an optional numeric bonus and converts multiplier notation when requested.
     *
     * @param bonuses destination stat map
     * @param stat affected stat
     * @param fields parsed properties
     * @param key property name
     * @param multiplier true when a factor such as 1.2 represents a 20% bonus
     */
    private static void putIfPresent(Map<StatType, Double> bonuses, StatType stat,
                                     Map<String, String> fields, String key, boolean multiplier) {
        String raw = fields.get(key);
        if (raw == null) {
            return;
        }
        double value = parseNumber(raw);
        if (multiplier) {
            value -= 1.0;
        }
        bonuses.put(stat, value);
    }

    /**
     * Parses a number, accepting percentages such as {@code 10%}.
     *
     * @param raw configured numeric value
     * @return decimal value
     */
    private static double parseNumber(String raw) {
        String value = raw.strip();
        if (value.endsWith("%")) {
            return Double.parseDouble(value.substring(0, value.length() - 1).strip()) / 100.0;
        }
        return Double.parseDouble(value);
    }

    /**
     * Reads a required integer property.
     *
     * @param fields parsed properties
     * @param key property name
     * @return parsed integer
     */
    private static int integer(Map<String, String> fields, String key) {
        return Integer.parseInt(required(fields, key));
    }

    /**
     * Reads a required non-blank property.
     *
     * @param fields parsed properties
     * @param key property name
     * @return property value
     */
    private static String required(Map<String, String> fields, String key) {
        String value = fields.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("missing required property: " + key);
        }
        return value;
    }

    /**
     * Creates a source-aware configuration exception.
     *
     * @param path configuration path
     * @param lineNumber source line number
     * @param message error details
     * @return formatted exception
     */
    private static IOException invalid(String path, int lineNumber, String message) {
        return new IOException(path + ":" + lineNumber + ": " + message);
    }

    /**
     * Creates a source-aware configuration exception with its original cause.
     *
     * @param path configuration path
     * @param lineNumber source line number
     * @param message error details
     * @param cause original parsing failure
     * @return formatted exception
     */
    private static IOException invalid(String path, int lineNumber, String message, Throwable cause) {
        return new IOException(path + ":" + lineNumber + ": " + message, cause);
    }
}
