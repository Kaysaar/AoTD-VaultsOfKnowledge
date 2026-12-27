package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public class AoTDFleijaPayload extends BaseCombatLayeredRenderingPlugin implements DamageDealtModifier {
    private static final String SHIELD_ROCKET_ID = "aotd_fleija_rocket";
    private static final String NANITE_ROCKET_ID = "aotd_fleija_nanite_rocket";
    private static final int EMP_RESISTANCE = 3;
    private static final float BRAKING_RANGE = 450f;
    private static final float DEPLOY_RANGE = 220f;
    private static final float HOLD_RANGE = 80f;
    private static final float MIN_APPROACH_TIME = 1.5f;
    private static final float MAX_APPROACH_TIME = 18f;
    private static final float APPROACH_SPEED = 75f;
    private static final float SALVO_SPEED = 45f;
    private static final float BRAKING_RATE = 100f;
    private static final float[] SHIELD_TUBES = {21f, 13f, 5f};
    private static final float[] CORROSION_TUBES = {-3f, -7f, -11f, -15f};
    private static final float TUBE_OFFSET = 7f;
    private static final float RIGHT_ANGLE = 90f;
    private static final float LAUNCH_FLASH_SIZE = 12f;
    private static final float LAUNCH_FLASH_DURATION = 0.1f;
    private static final float LAUNCH_PITCH = 0.8f;
    private static final float LAUNCH_VOLUME = 0.6f;
    private static final float PAIR_INTERVAL = 0.25f;
    private static final float STAGE_DELAY = 0.45f;
    private static final float EJECTION_ANGLE = 65f;
    private static final float ANGLE_STEP = 8f;
    private static final float EJECTION_TIME = 0.25f;
    private static final float EJECTION_SPEED = 220f;
    private static final float ROCKET_SPEED = 520f;
    private static final float ROCKET_MAX_SPEED = 900f;
    private static final float ROCKET_TURN_RATE = 900f;
    private static final float ROCKET_APPROACH_TIME = 0.75f;
    private static final float EXHAUST_OFFSET = -10f;
    private static final float TRAIL_SPACING = 5f;
    private static final float TRAIL_VIEW_MARGIN = 250f;
    private static final float TRAIL_DURATION = 0.4f;
    private static final float MAX_TRAIL_LENGTH = ROCKET_MAX_SPEED * TRAIL_DURATION;
    private static final float TENEBRIUM_GLOW_SIZE = 13f;
    private static final float TENEBRIUM_GLOW_BRIGHTNESS = 0.65f;
    private static final float NANITE_SMOKE_SIZE = 10f;
    private static final float NANITE_SMOKE_OPACITY = 0.7f;
    private static final float OVERLOAD_DURATION = 5f;
    private static final float FLASH_SIZE = 75f;
    private static final float FLASH_DURATION = 0.22f;
    private static final float ARC_WIDTH = 6f;
    private static final Color SHIELD_COLOR = new Color(90, 185, 255);
    private static final Color TENEBRIUM_COLOR = new Color(255, 35, 55);
    private static final Color NANITE_COLOR = new Color(180, 180, 180);

    private final MissileAPI carrier;
    private final WeaponAPI weapon;
    private final ShipAPI source;
    private final float fluxPerRocket;
    private final ShipAPI target;
    private final int owner;
    private final Map<MissileAPI, Vector2f> rocketTrails = new LinkedHashMap<>();
    private AoTDFleijaCorrosion corrosion;
    private float speed;
    private float elapsed;
    private float nextPair;
    private boolean deploying;
    private boolean intercepted;
    private int pairs;
    private boolean corrosive;
    private boolean hit;
    private boolean expired;

    public AoTDFleijaPayload(MissileAPI carrier, ShipAPI target) {
        this.carrier = carrier;
        this.target = target;
        weapon = carrier.getWeapon();
        source = carrier.getSource();
        speed = carrier.getSpec().getLaunchSpeed();
        fluxPerRocket = carrier.getDamageAmount() / (SHIELD_TUBES.length * 2f);
        owner = carrier.getOwner();
        carrier.setEmpResistance(EMP_RESISTANCE);
        source.addListener(this);
    }

    @Override
    public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (param != carrier) return null;
        damage.getModifier().modifyMult(AoTDFleijaEffect.CARRIER_ID, 0f);
        return AoTDFleijaEffect.CARRIER_ID;
    }

    @Override
    public void init(CombatEntityAPI entity) {
        super.init(entity);
        entity.getLocation().set(carrier.getLocation());
    }

    @Override
    public void advance(float amount) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (expired || engine.isPaused() || amount <= 0f) return;
        if (!AoTDFleijaEffect.isValidTarget(engine, owner, target)) {
            expired = true;
            return;
        }
        elapsed += amount;
        if (!intercepted && (!corrosive || pairs < CORROSION_TUBES.length)) {
            intercepted = !engine.isEntityInPlay(carrier) || carrier.getHitpoints() <= 0f || carrier.isFizzling()
                    || carrier.isFading() || carrier.didDamage() || carrier.getOwner() != owner;
            if (!intercepted) {
                advanceCarrier(amount);
                if (!deploying) return;
            }
        }

        advanceRockets(engine, amount);
        float[] tubes = corrosive ? CORROSION_TUBES : SHIELD_TUBES;
        while (!intercepted && pairs < tubes.length && elapsed >= nextPair) {
            launchPair(engine, tubes[pairs]);
            pairs++;
            nextPair += PAIR_INTERVAL;
            if (corrosive && pairs == tubes.length) carrier.flameOut();
        }
        if (!rocketTrails.isEmpty() || (!intercepted && pairs < tubes.length)) return;
        if (!hit || corrosive || pairs < tubes.length) {
            expired = true;
            return;
        }
        ShieldAPI shield = target.getShield();
        if (shield != null) {
            if (shield.isOn()) shield.toggleOff();
            FluxTrackerAPI flux = target.getFluxTracker();
            if (flux.getOverloadTimeRemaining() < OVERLOAD_DURATION) {
                flux.beginOverloadWithTotalBaseDuration(OVERLOAD_DURATION);
            }
        }
        if (intercepted) {
            expired = true;
            return;
        }
        corrosive = true;
        hit = false;
        pairs = 0;
        nextPair = elapsed + STAGE_DELAY;
    }

    private void advanceCarrier(float amount) {
        Vector2f point = carrier.getLocation();
        entity.getLocation().set(point);
        float distance = MathUtils.getDistance(point, target.getLocation()) - Misc.getTargetingRadius(point, target, true);
        if (!deploying && elapsed >= MIN_APPROACH_TIME && (distance <= DEPLOY_RANGE || elapsed >= MAX_APPROACH_TIME)) {
            deploying = true;
            nextPair = elapsed;
        }

        float desiredSpeed = carrier.getMaxSpeed();
        if (deploying || distance <= BRAKING_RANGE) {
            Vector2f heading = Misc.getUnitVector(point, target.getLocation());
            float retreatSpeed = Vector2f.dot(heading, target.getVelocity());
            float closingSpeed = deploying ? SALVO_SPEED : APPROACH_SPEED;
            if (distance <= HOLD_RANGE) closingSpeed = 0f;
            desiredSpeed = Math.min(desiredSpeed, Math.max(0f, retreatSpeed + closingSpeed));
        }
        if (speed > desiredSpeed) {
            speed = Math.max(desiredSpeed, speed - BRAKING_RATE * amount);
        } else {
            speed = Math.min(desiredSpeed, speed + carrier.getAcceleration() * amount);
        }
        float facing = turnTowardsTarget(carrier, carrier.getMaxTurnRate(), amount);
        steer(carrier, facing, speed);
    }

    private float turnTowardsTarget(MissileAPI missile, float turnRate, float amount) {
        float heading = VectorUtils.getAngle(missile.getLocation(), target.getLocation());
        float turn = MathUtils.getShortestRotation(missile.getFacing(), heading);
        float limit = turnRate * amount;
        return missile.getFacing() + Math.max(-limit, Math.min(limit, turn));
    }

    private void launchPair(CombatEngineAPI engine, float offset) {
        float facing = carrier.getFacing();
        Vector2f center = MathUtils.getPoint(carrier.getLocation(), offset, facing);
        float spread = EJECTION_ANGLE + ANGLE_STEP * pairs;
        Vector2f left = MathUtils.getPoint(center, TUBE_OFFSET, facing + RIGHT_ANGLE);
        Vector2f right = MathUtils.getPoint(center, TUBE_OFFSET, facing - RIGHT_ANGLE);
        launchRocket(engine, left, facing + spread);
        launchRocket(engine, right, facing - spread);
        Global.getSoundPlayer().playSound("annihilator_fire", LAUNCH_PITCH, LAUNCH_VOLUME, center, carrier.getVelocity());
    }

    private void launchRocket(CombatEngineAPI engine, Vector2f point, float angle) {
        String rocketId = corrosive ? NANITE_ROCKET_ID : SHIELD_ROCKET_ID;
        CombatEntityAPI projectile = engine.spawnProjectile(source, weapon, weapon.getId(), rocketId, point, angle, null);
        if (projectile instanceof MissileAPI rocket) {
            Color color = corrosive ? NANITE_COLOR : TENEBRIUM_COLOR;
            engine.addHitParticle(point, carrier.getVelocity(), LAUNCH_FLASH_SIZE, 1f, LAUNCH_FLASH_DURATION, color);
            rocket.setDamageAmount(0f);
            if (rocket.getMaxSpeed() < ROCKET_MAX_SPEED) {
                float bonus = ROCKET_MAX_SPEED - rocket.getMaxSpeed();
                rocket.getEngineStats().getMaxSpeed().modifyFlat(rocketId, bonus);
                rocket.updateMaxSpeed();
            }
            steer(rocket, angle, EJECTION_SPEED);
            Vector2f exhaust = MathUtils.getPoint(point, EXHAUST_OFFSET, angle);
            rocketTrails.put(rocket, exhaust);
        }
    }

    private void steer(MissileAPI missile, float angle, float speed) {
        missile.setFacing(angle);
        Vector2f velocity = Misc.getUnitVectorAtDegreeAngle(angle);
        velocity.scale(speed);
        missile.getVelocity().set(velocity);
    }

    private void advanceTrail(CombatEngineAPI engine, MissileAPI rocket, Vector2f last) {
        ShipEngineControllerAPI controller = rocket.getEngineController();
        if (controller != null) controller.forceShowAccelerating();
        Vector2f exhaust = MathUtils.getPoint(rocket.getLocation(), EXHAUST_OFFSET, rocket.getFacing());
        float distance = MathUtils.getDistance(last, exhaust);
        if (distance < TRAIL_SPACING) return;
        FogOfWarAPI fog = engine.getFogOfWar(0);
        if (distance > MAX_TRAIL_LENGTH || !engine.getViewport().isNearViewport(exhaust, TRAIL_VIEW_MARGIN)
                || (fog != null && !fog.isVisible(exhaust))) {
            last.set(exhaust);
            return;
        }
        float dx = (exhaust.x - last.x) * TRAIL_SPACING / distance;
        float dy = (exhaust.y - last.y) * TRAIL_SPACING / distance;
        Vector2f drift = new Vector2f();
        for (float offset = TRAIL_SPACING; offset <= distance; offset += TRAIL_SPACING) {
            last.translate(dx, dy);
            Vector2f point = new Vector2f(last);
            if (corrosive) {
                engine.addSmokeParticle(point, drift, NANITE_SMOKE_SIZE, NANITE_SMOKE_OPACITY, TRAIL_DURATION, NANITE_COLOR);
            } else {
                engine.addSmoothParticle(point, drift, TENEBRIUM_GLOW_SIZE, TENEBRIUM_GLOW_BRIGHTNESS, TRAIL_DURATION, TENEBRIUM_COLOR);
            }
        }
    }

    private void advanceRockets(CombatEngineAPI engine, float amount) {
        Iterator<Map.Entry<MissileAPI, Vector2f>> iterator = rocketTrails.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<MissileAPI, Vector2f> trail = iterator.next();
            MissileAPI rocket = trail.getKey();
            if (!engine.isEntityInPlay(rocket) || rocket.isFizzling() || rocket.getOwner() != owner) {
                iterator.remove();
                continue;
            }
            advanceTrail(engine, rocket, trail.getValue());
            Vector2f point = rocket.getLocation();
            if (rocket.getElapsed() < EJECTION_TIME) continue;
            float radius = Misc.getTargetingRadius(point, target, !corrosive);
            float distance = MathUtils.getDistance(point, target.getLocation());
            float rocketSpeed = Math.min(ROCKET_MAX_SPEED, Math.max(ROCKET_SPEED, (distance - radius) / ROCKET_APPROACH_TIME));
            if (distance > radius + rocketSpeed * amount) {
                float facing = turnTowardsTarget(rocket, ROCKET_TURN_RATE, amount);
                steer(rocket, facing, rocketSpeed);
                continue;
            }
            float bearing = VectorUtils.getAngle(target.getLocation(), point);
            Vector2f contact = MathUtils.getPoint(target.getLocation(), radius, bearing);
            impact(engine, contact);
            engine.removeEntity(rocket);
            iterator.remove();
        }
    }

    private void impact(CombatEngineAPI engine, Vector2f point) {
        Color color = corrosive ? NANITE_COLOR : SHIELD_COLOR;
        engine.addHitParticle(point, target.getVelocity(), FLASH_SIZE, 1f, FLASH_DURATION, color);
        if (corrosive) {
            if (corrosion == null) {
                Global.getSoundPlayer().playSound("devouring_swarm_hit_ship", 1f, 1f, point, target.getVelocity());
                corrosion = new AoTDFleijaCorrosion(source, target, owner);
                engine.addLayeredRenderingPlugin(corrosion);
            }
            corrosion.queueImpact(point);
        } else {
            engine.spawnEmpArcVisual(point, target, target.getLocation(), target, ARC_WIDTH, SHIELD_COLOR, Color.WHITE);
            if (target.getShield() != null) {
                target.getFluxTracker().increaseFlux(fluxPerRocket, true);
            }
        }
        hit = true;
    }

    @Override
    public boolean isExpired() {
        return expired;
    }

    @Override
    public void cleanup() {
        source.removeListener(this);
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine.isEntityInPlay(carrier)) engine.removeEntity(carrier);
        for (MissileAPI rocket : rocketTrails.keySet()) {
            if (engine.isEntityInPlay(rocket)) engine.removeEntity(rocket);
        }
        if (!corrosive || !hit) target.removeCustomData(AoTDFleijaEffect.CARRIER_ID);
    }
}
