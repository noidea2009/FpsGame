package player;

/**
 * Final combat values of a player after equipment and buffs.
 *
 * @param damage           damage per hit without a critical hit
 * @param attacksPerSecond attack rate of the active mode
 * @param critChance       critical hit chance, from 0 to 1
 * @param damageReduction  fraction of incoming damage removed
 * @param moveSpeed        movement speed, in tiles per second
 * @param projectileSpeed  projectile speed, in tiles per second
 * @param pierce           targets a projectile passes through
 * @param bounce           wall bounces of a projectile
 *
 * @TODO damage-reduction, defense, max health changes etc. should also be handled here
 */
public record StatSheet(int damage, double attacksPerSecond, double critChance,
                        double damageReduction, double moveSpeed,
                        double projectileSpeed, int pierce, int bounce) {
}