package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.MathUtils;

import java.awt.*;

public class AoTDFleijaEffect implements EveryFrameWeaponEffectPlugin, OnFireEffectPlugin {
    public static final String LAUNCHER_ICON = "graphics/weapons/aotd_fleja.png";
    public static final String CARRIER_ID = "aotd_fleija_missile";
    private static final int NEUTRAL_OWNER = 100;
    private static final float MISSILE_OFFSET = 7f;
    private static final Color EMPTY_RACK = new Color(255, 255, 255, 0);

    private SpriteAPI loadedMissile;
    private boolean spent;
    private ShipAPI target;

    @Override
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        if (loadedMissile == null) {
            loadedMissile = weapon.getBarrelSpriteAPI();
            if (loadedMissile != null) {
                loadedMissile.setCenterY(loadedMissile.getHeight() * 0.5f - MISSILE_OFFSET);
            }
        }
        if (engine.isPaused() || weapon.getShip() == null) return;
        if (weapon.getMaxAmmo() > 1) weapon.setMaxAmmo(1);
        if (spent) {
            if (weapon.getAmmo() > 0) weapon.setAmmo(0);
            weapon.setForceNoFireOneFrame(true);
            return;
        }
        if (weapon.getAmmo() > 1) weapon.setAmmo(1);

        ShipAPI source = weapon.getShip();
        WeaponGroupAPI group = source.getWeaponGroupFor(weapon);
        target = source.getShipTarget();
        if (group != null && group.isAutofiring()) {
            AutofireAIPlugin ai = group.getAutofirePlugin(weapon);
            if (ai != null && ai.getTargetShip() != null) target = ai.getTargetShip();
        }
        if (canLock(engine, weapon, target)) return;
        target = null;
        weapon.setForceNoFireOneFrame(true);
        if (source == engine.getPlayerShip() && group != null && group == source.getSelectedGroupAPI()) {
            engine.maintainStatusForPlayerShip(this, LAUNCHER_ICON, "FLEIJA", "Select an enemy ship in range", false);
        }
    }

    private boolean canLock(CombatEngineAPI engine, WeaponAPI weapon, ShipAPI ship) {
        int owner = weapon.getShip().getOwner();
        if (!isValidTarget(engine, owner, ship) || !engine.isAwareOf(owner, ship)) return false;
        if (ship.getCustomData().containsKey(CARRIER_ID)) return false;
        float radius = Misc.getTargetingRadius(weapon.getLocation(), ship, true);
        return MathUtils.getDistance(weapon.getLocation(), ship.getLocation()) <= weapon.getRange() + radius;
    }

    public static boolean isValidTarget(CombatEngineAPI engine, int owner, ShipAPI ship) {
        return ship != null && ship.getOwner() != owner && ship.getOwner() != NEUTRAL_OWNER
                && ship.isAlive() && !ship.isFighter() && !ship.isShuttlePod() && !ship.isPiece()
                && engine.isEntityInPlay(ship);
    }

    @Override
    public void onFire(DamagingProjectileAPI projectile, WeaponAPI weapon, CombatEngineAPI engine) {
        if (!(projectile instanceof MissileAPI missile) || !CARRIER_ID.equals(projectile.getProjectileSpecId())) return;
        if (spent || !canLock(engine, weapon, target)) {
            engine.removeEntity(missile);
            if (!spent) weapon.setAmmo(1);
            return;
        }
        spent = true;
        if (loadedMissile != null) loadedMissile.setColor(EMPTY_RACK);
        target.setCustomData(CARRIER_ID, true);
        engine.addLayeredRenderingPlugin(new AoTDFleijaPayload(missile, target));
        target = null;
    }
}
