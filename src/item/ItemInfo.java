package item;

/**
 * Display details shared by every item.
 *
 * @param description text shown to the player
 * @param iconPath    64x64 icon asset path; empty for the placeholder
 */
public record ItemInfo(String description, String iconPath) {
}
