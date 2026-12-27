package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.MathUtils;

import java.awt.*;

public class AoTDRelicEffect implements EveryFrameWeaponEffectPlugin {
    private static final Color GOLD_ACCENT = new Color(255, 230, 100, 255);
    private static final Color DARK_GOLD = new Color(205, 173, 0, 255);

    private static final String GUNGNIR_ICON = "graphics/icons/hud/Gungnir_icon.png";
    private static final float OVERLOAD_ARCS_PER_SECOND = 5f;
    private static final float OVERLOAD_DAMAGE = 50f;
    private static final float OVERLOAD_EMP = 200f;
    private static final float OVERLOAD_RANGE = 150f;
    private static final float MIN_ARC_WIDTH = 10f;
    private static final float MAX_ARC_WIDTH = 20f;

    private transient AoTDGungnirCharge charge;
    private float lastChargeLevel;

    public float reloadTime = 25f;
    public float timeSpent;
    public transient boolean reloading;

    public static boolean hasCompatibleCircuit(ShipVariantAPI variant) {
        return variant != null && variant.hasHullMod("aotd_first_battlegroup");
    }

    public void initReload(ShipAPI ship) {
        if (charge != null) {
            charge.finish(true);
            charge = null;
        }
        timeSpent = 0f;
        reloading = !hasCompatibleCircuit(ship.getVariant());
    }

    @Override
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        if (weapon == null || amount < 0f || engine.isPaused()) return;
        float chargeLevel = weapon.getCooldownRemaining() > 0f ? 0f : weapon.getChargeLevel();
        if (reloading) advanceReload(amount, engine, weapon);
        if (weapon.isFiring()) checkOverload(amount, engine, weapon);

        boolean charging = !reloading && chargeLevel > 0f && chargeLevel >= lastChargeLevel
                && weapon.isFiring() && !weapon.isDisabled() && weapon.getShip().isAlive();
        if (charging) {
            if (charge == null) {
                charge = new AoTDGungnirCharge(weapon);
                engine.addLayeredRenderingPlugin(charge);
            }
        } else if (charge != null) {
            charge.finish(false);
            charge = null;
        }
        lastChargeLevel = chargeLevel;
    }

    private void advanceReload(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        timeSpent += amount;
        if (timeSpent > reloadTime) {
            timeSpent = 0f;
            reloading = false;
            weapon.setForceDisabled(false);
            return;
        }

        weapon.setForceDisabled(true);
        if (weapon.getShip() == engine.getPlayerShip()) {
            engine.maintainStatusForPlayerShip(
                    weapon.toString(),
                    GUNGNIR_ICON,
                    "Gungnir: Recharging",
                    Misc.getRoundedValue(Math.max(0f, reloadTime - timeSpent)) + " seconds remaining",
                    false
            );
        }
    }

    private void checkOverload(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        ShipAPI source = weapon.getShip();
        if (source.getOwner() != 0 || Math.random() >= OVERLOAD_ARCS_PER_SECOND * amount) return;
        if (source.isStationModule() || source.isStation()) return;
        for (WeaponAPI other : source.getAllWeapons()) {
            if (other == weapon || !other.isFiring() || !other.getId().contentEquals(weapon.getId())) continue;
            float width = MathUtils.getRandomNumberInRange(MIN_ARC_WIDTH, MAX_ARC_WIDTH);
            engine.spawnEmpArc(source, weapon.getFirePoint(0), source, source, DamageType.ENERGY,
                    OVERLOAD_DAMAGE, OVERLOAD_EMP, OVERLOAD_RANGE, null, width, GOLD_ACCENT, DARK_GOLD);
            break;
        }
    }
}
