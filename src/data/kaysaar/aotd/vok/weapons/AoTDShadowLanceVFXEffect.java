package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import data.kaysaar.aotd.vok.plugins.ReflectionUtilis;
import org.lwjgl.util.vector.Vector2f;

import static data.kaysaar.aotd.vok.plugins.ReflectionUtilis.getFloatFieldNameMatchingValue;
import static data.kaysaar.aotd.vok.weapons.AoTDShadowLanceRift.*;

public class AoTDShadowLanceVFXEffect implements EveryFrameWeaponEffectPlugin {
    private static final String WEAPON_ID = "aotd_shadowlance";
    private static final String ICON = "graphics/icons/hud/aotd_shadowlance_icon.png";
    private static final float FLUX_PER_SECOND = 2000f;
    private static final float MIN_CHARGE_DURATION = 1f;
    private static final float BASE_CHARGE_TIME = 1f;
    private static final float BASE_FIRING_TIME = 1.7f;
    private static final float FIRING_TIME_MULT = 2f;
    private static final float HALF_CHARGE = 0.5f;
    private static final float COOLDOWN_WARNING_END = 0.1f;
    private static final float AI_FLUX_THRESHOLD = 0.8f;
    private static final float AIM_TOLERANCE = 5f;
    private static final float AIM_STEP = 0.07f;
    private static final float WEAPON_WARNING_END = 0.95f;
    private static final float FIRE_SOUND_START = 0.98f;
    private static final float DEFENSE_LOCK_START = 0.99f;
    private static final float NEGATIVE_FLUX_CORRECTION = 15f;

    private static final float FIRE_PITCH = 0.9f;
    private static final float FIRE_VOLUME = 2f;
    private static final float BEAM_PITCH = 0.7f;
    private static final float BEAM_VOLUME = 0.8f;
    private static final float MIN_CHARGE_PITCH = 0.3f;
    private static final float MIN_CHARGE_VOLUME = 0.9f;

    private static final float VIEWPORT_MARGIN = 250f;
    private static final float MIN_PARTICLE_INTERVAL = 0.06f;
    private static final float MAX_PARTICLE_INTERVAL = 0.09f;
    private static final float PARTICLE_DURATION = 0.12f;
    private static final float CHARGE_PARTICLE_SIZE = 10f;
    private static final float CHARGE_SIZE_BONUS = 12f;
    private static final float FLUX_SIZE_BONUS = 10f;
    private static final float CHARGE_BRIGHTNESS = 0.6f;
    private static final float DISCHARGE_RADIUS = 75f;
    private static final float FLUX_RADIUS_BONUS = 50f;
    private static final float FLASH_BRIGHTNESS = 1f;
    private static final float NEBULA_SIZE_MULT = 2f;
    private static final float NEBULA_RAMP_UP = 0f;
    private static final float NEBULA_FULL_BRIGHTNESS_FRACTION = 0.2f;
    private static final float NEBULA_DURATION = 0.35f;

    private final IntervalUtil particleInterval = new IntervalUtil(MIN_PARTICLE_INTERVAL, MAX_PARTICLE_INTERVAL);
    private float fluxLoad;
    private float charge;
    private float initialFlux;
    private boolean hasFired;
    private boolean chargeStarted;
    private boolean initialized;
    private boolean playedFireSound;

    private transient String firingTimeField = "";
    private transient String beamStatusField = "";
    private transient String chargeTimeField = "";

    @Override
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        if (engine.isPaused() || weapon == null || amount < 0) {
            //Added amount <0 because in Refit Screen this script is being initalized with amount being max negative float
            return;
        }

        ShipAPI ship = weapon.getShip();

        // Purple Nebula's Code Regarding AI ==================================
        ShipAPI enemyShip = Misc.findClosestShipEnemyOf(
                ship,
                ship.getLocation(),
                ShipAPI.HullSize.CRUISER,
                weapon.getRange(),
                true
        );

        // Part of AI behavior - Purple Nebula
        if (enemyShip != null && ship.getShipAI() != null) {
            // Set target to the closest enemy ship of Cruiser-size or bigger
            ship.setShipTarget(enemyShip);
            ship.getShipAI().setTargetOverride(enemyShip);
            // Control angle of ship towards enemy ship
            float desiredAngle = Misc.getAngleInDegrees(ship.getLocation(), enemyShip.getLocation());
            boolean withinAngleCheck = ship.getFacing() <= desiredAngle + AIM_TOLERANCE
                    && ship.getFacing() >= desiredAngle - AIM_TOLERANCE;

            if (withinAngleCheck) {
                if (weapon.getCurrAngle() > desiredAngle) weapon.setCurrAngle(weapon.getCurrAngle() - AIM_STEP);
                else if (weapon.getCurrAngle() < desiredAngle) weapon.setCurrAngle(weapon.getCurrAngle() + AIM_STEP);
                else return;
            }
        }

        ShipwideAIFlags aiFlags = ship.getAIFlags();
        aiFlags.unsetFlag(ShipwideAIFlags.AIFlags.BACK_OFF_MIN_RANGE);
        aiFlags.removeFlag(ShipwideAIFlags.AIFlags.BACK_OFF_MIN_RANGE);
        aiFlags.unsetFlag(ShipwideAIFlags.AIFlags.BACKING_OFF);
        aiFlags.removeFlag(ShipwideAIFlags.AIFlags.BACKING_OFF);
        aiFlags.unsetFlag(ShipwideAIFlags.AIFlags.BACK_OFF_MAX_RANGE);
        aiFlags.removeFlag(ShipwideAIFlags.AIFlags.BACK_OFF_MAX_RANGE);
        aiFlags.unsetFlag(ShipwideAIFlags.AIFlags.BACK_OFF);
        aiFlags.removeFlag(ShipwideAIFlags.AIFlags.BACK_OFF);
        aiFlags.setFlag(ShipwideAIFlags.AIFlags.DO_NOT_BACK_OFF);

        // Mayu's Code regarding VFX Effect
        if (weapon.getCooldownRemaining() > COOLDOWN_WARNING_END) {
            if (ship == engine.getPlayerShip()) {
                engine.maintainStatusForPlayerShip(
                        weapon.toString(),
                        ICON,
                        "Entropy Lance: Recharging",
                        Misc.getRoundedValue(weapon.getCooldownRemaining()) + " seconds remaining",
                        false
                );
            }
        }

        if (!initialized) {
            weapon.ensureClonedSpec();
            Object tracker = ReflectionUtilis.invokeMethodWithAutoProjection("getWeaponTracker", weapon);
            firingTimeField = getFloatFieldNameMatchingValue(tracker, BASE_FIRING_TIME);
            beamStatusField = ReflectionUtilis.findFieldWithMatchingCtor(tracker);
            Object beamStatus = ReflectionUtilis.getPrivateVariable(beamStatusField, tracker);
            chargeTimeField = getFloatFieldNameMatchingValue(beamStatus, BASE_CHARGE_TIME);
            initialized = true;
        }

        if (weapon.isFiring()) {
            advanceFiring(engine, weapon, ship);
        } else {
            restoreWeapons(weapon, ship, enemyShip);
        }

        if (weapon.isFiring() && charge != HALF_CHARGE) {
            charge = weapon.getChargeLevel();
            if (!hasFired && charge <= 1f) {
                if (ship == engine.getPlayerShip() && initialFlux > 0f) {
                    engine.maintainStatusForPlayerShip(
                            ship + "TOOLTIP_2",
                            ICON,
                            "Entropy Lance",
                            "Converting flux through Tenebrium cells",
                            false
                    );
                }
                float remainingFlux = initialFlux - (initialFlux * charge);
                ship.getFluxTracker().setCurrFlux(remainingFlux);
                ship.getFluxTracker().setHardFlux(remainingFlux);
                Global.getSoundPlayer().playLoop("shadowlance_charge",
                        ship, Math.max(MIN_CHARGE_PITCH, charge), Math.max(MIN_CHARGE_VOLUME, charge),
                        weapon.getLocation(), ship.getVelocity());
                advanceCharge(amount, engine, weapon);
                hasFired = charge == 1f;
            }
        } else {
            hasFired = false;
            playedFireSound = false;
            charge = 0f;
        }
    }

    private void startCharge(CombatEngineAPI engine, WeaponAPI weapon, ShipAPI ship) {
        Object tracker = ReflectionUtilis.invokeMethodWithAutoProjection("getWeaponTracker", weapon);
        Object beamStatus = ReflectionUtilis.getPrivateVariable(beamStatusField, tracker);
        initialFlux = ship.getCurrFlux();
        fluxLoad = Math.min(1f, initialFlux / Math.max(1f, ship.getMaxFlux()));
        engine.addLayeredRenderingPlugin(new AoTDShadowLanceCharge(weapon, fluxLoad)).getLocation().set(weapon.getLocation());
        float seconds = Math.max(MIN_CHARGE_DURATION, initialFlux / FLUX_PER_SECOND);
        ReflectionUtilis.setPrivateVariableFromSuperclass(firingTimeField, tracker, seconds * FIRING_TIME_MULT);
        ReflectionUtilis.setPrivateVariableFromSuperclass(chargeTimeField, beamStatus, seconds);
        chargeStarted = true;
    }

    private void advanceFiring(CombatEngineAPI engine, WeaponAPI weapon, ShipAPI ship) {
        boolean lockDefenses = hasFired || charge >= DEFENSE_LOCK_START;
        if (lockDefenses) {
            ship.setDefenseDisabled(true);
            ship.setShipSystemDisabled(true);
            correctNegativeFlux(ship);
            showFiringStatus(engine, ship, "Defensive systems and weapons are disabled");
        }
        if (charge == HALF_CHARGE) return;
        if (!chargeStarted) startCharge(engine, weapon, ship);

        if (!playedFireSound && (hasFired || charge >= FIRE_SOUND_START)) {
            playedFireSound = true;
            Global.getSoundPlayer().playSound("shadowlance_on_fire", FIRE_PITCH, FIRE_VOLUME,
                    weapon.getLocation(), ship.getVelocity());
        }
        if (hasFired) {
            Global.getSoundPlayer().playLoop("shadowlance_fire", ship, BEAM_PITCH, BEAM_VOLUME,
                    weapon.getLocation(), ship.getVelocity());
        }
        if (lockDefenses) correctNegativeFlux(ship);

        for (WeaponAPI other : ship.getAllWeapons()) {
            if (other.getId().equals(WEAPON_ID) || other.isDecorative()) continue;
            other.setForceDisabled(true);
        }
        if (charge < WEAPON_WARNING_END) {
            showFiringStatus(engine, ship, "Weapons are disabled");
        }
    }

    private void correctNegativeFlux(ShipAPI ship) {
        if (ship.getFluxTracker().getCurrFlux() < 0f) {
            ship.getFluxTracker().increaseFlux(NEGATIVE_FLUX_CORRECTION, true);
        }
    }

    private void showFiringStatus(CombatEngineAPI engine, ShipAPI ship, String text) {
        if (ship == engine.getPlayerShip()) {
            engine.maintainStatusForPlayerShip(ship, ICON, "Entropy Lance: Currently firing", text, true);
        }
    }

    private void restoreWeapons(WeaponAPI weapon, ShipAPI ship, ShipAPI enemyShip) {
        for (WeaponAPI otherWeapon : ship.getAllWeapons()) {
            if (otherWeapon.getId().equals(WEAPON_ID) && ship.getShipAI() != null) {
                if (ship.getCurrFlux() < ship.getMaxFlux() * AI_FLUX_THRESHOLD) {
                    weapon.setForceDisabled(true);
                } else if (enemyShip != null) {
                    float desiredAngle = Misc.getAngleInDegrees(ship.getLocation(), enemyShip.getLocation());
                    float distanceToTarget = Misc.getDistance(ship.getLocation(), enemyShip.getLocation());
                    boolean withinAngleCheck = ship.getFacing() <= desiredAngle + AIM_TOLERANCE
                            && ship.getFacing() >= desiredAngle - AIM_TOLERANCE;
                    boolean withinRangeCheck = distanceToTarget < weapon.getRange();
                    if (withinAngleCheck && withinRangeCheck) {
                        weapon.setForceDisabled(false);
                    }
                }
            } else {
                otherWeapon.setForceDisabled(false);
            }
        }

        ship.setShipSystemDisabled(false);
        ship.setDefenseDisabled(false);
        chargeStarted = false;
    }

    public float getFluxLoad() {
        return fluxLoad;
    }

    private void advanceCharge(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        Vector2f center = charge == 1f ? weapon.getFirePoint(0) : weapon.getLocation();
        if (!engine.getViewport().isNearViewport(center, VIEWPORT_MARGIN)) return;
        FogOfWarAPI fog = engine.getFogOfWar(0);
        if (fog != null && !fog.isVisible(center)) return;
        Vector2f velocity = weapon.getShip().getVelocity();
        if (charge == 1f) {
            float radius = DISCHARGE_RADIUS + FLUX_RADIUS_BONUS * fluxLoad;
            float flashSize = radius * 2f;
            engine.addHitParticle(center, velocity, flashSize, FLASH_BRIGHTNESS, PARTICLE_DURATION, LIGHTNING);
            engine.addNegativeNebulaParticle(center, velocity, radius, NEBULA_SIZE_MULT, NEBULA_RAMP_UP,
                    NEBULA_FULL_BRIGHTNESS_FRACTION, NEBULA_DURATION, DARKEN);
            return;
        }

        particleInterval.advance(amount);
        if (!particleInterval.intervalElapsed()) return;
        float size = CHARGE_PARTICLE_SIZE + charge * (CHARGE_SIZE_BONUS + FLUX_SIZE_BONUS * fluxLoad);
        float brightness = charge * CHARGE_BRIGHTNESS;
        engine.addHitParticle(center, velocity, size, brightness, PARTICLE_DURATION, GLOW);
    }
}
