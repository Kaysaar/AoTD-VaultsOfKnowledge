package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.EmpArcEntityAPI.EmpArcParams;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.loading.DamagingExplosionSpec;
import org.lazywizard.lazylib.CollisionUtils;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lazywizard.lazylib.combat.entities.SimpleEntity;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.ArrayList;

public class AoTDGungnirRelicPhaseRounds implements OnHitEffectPlugin, OnFireEffectPlugin {
    private static final float EMP_DAMAGE_MULTIPLIER = 2f;
    public static final float PIERCE_DAMAGE_MULTIPLIER = 0.3f;
    public static final float PEN_EXPLOSIONS = 8f;
    private static final float PIERCE_RADIUS_MULT = 1.45f;
    private static final float PROJECTILE_CLEARANCE = 10f;

    private static final String ARC_SOUND = "tachyon_lance_emp_impact";
    private static final Color SHIELD_ARC_COLOR = new Color(94, 131, 255);
    private static final int SHIELD_ARC_COUNT = 7;
    private static final float SHIELD_ARC_OFFSET = 200f;
    private static final float SHIELD_ARC_RANGE = 1000f;
    private static final float SHIELD_ARC_WIDTH = 20f;
    private static final float PIERCE_ARC_DAMAGE = 50f;
    private static final float PIERCE_ARC_WIDTH = 30f;

    private static final float EXPLOSION_DURATION = 0.1f;
    private static final float EXPLOSION_RADIUS = 75f;
    private static final float CORE_RADIUS = 50f;
    private static final float FLASH_DURATION = 0.2f;
    private static final float MIN_PARTICLE_SIZE = 5f;
    private static final float PARTICLE_SIZE_RANGE = 7f;
    private static final float PARTICLE_DURATION = 0.8f;
    private static final int PARTICLE_COUNT = 40;
    private static final Color PARTICLE_COLOR = new Color(255, 212, 115);
    private static final Color EXPLOSION_COLOR = new Color(115, 65, 255);

    private static final float TARGET_RANGE = 56000f;
    private static final float TARGET_ANGLE = 20f;
    private static final float DEFENSE_DURATION = 5f;
    private static final float INITIAL_PHASE_LEVEL = 0.1f;

    @Override
    public void onHit(DamagingProjectileAPI projectile, CombatEntityAPI target, Vector2f point, boolean shieldHit,
                      ApplyDamageResultAPI damageResult, CombatEngineAPI engine) {
        AoTDGungnirRiftTrail.impact(engine, projectile, point, shieldHit);
        if (target instanceof ShipAPI ship) {
            if (shieldHit) {
                if (ship.getShield() != null && ship.getShield().isWithinArc(point)) {
                    AoTDGungnirRiftImpact.spawnShieldHit(engine, ship, point);
                    ship.getFluxTracker().increaseFlux(projectile.getEmpAmount() * EMP_DAMAGE_MULTIPLIER, true);
                    if (projectile.getSource() != null) spawnShieldArcs(engine, projectile, ship, point);
                }
                return;
            }
            AoTDGungnirRiftImpact.spawnPierce(engine, ship, point, projectile.getFacing());
        }
        doPierceScript(projectile, target, point);
    }

    private void spawnShieldArcs(CombatEngineAPI engine, DamagingProjectileAPI projectile, ShipAPI target, Vector2f point) {
        EmpArcParams params = new EmpArcParams();
        params.maxZigZagMult = 2f;
        params.glowAlphaMult = 0.9f;
        for (int i = 0; i < SHIELD_ARC_COUNT; i++) {
            float side = MathUtils.getRandomNumberInRange(0, 1) == 0 ? -90f : 90f;
            float angle = projectile.getFacing() - 180f + side;
            Vector2f arcTarget = MathUtils.getPoint(point, SHIELD_ARC_OFFSET, angle);
            engine.spawnEmpArc(projectile.getSource(), point, new SimpleEntity(arcTarget), target,
                    DamageType.ENERGY, 0f, 0f, SHIELD_ARC_RANGE, ARC_SOUND, SHIELD_ARC_WIDTH,
                    SHIELD_ARC_COLOR, Color.WHITE, params);
        }
    }

    public void doPierceScript(DamagingProjectileAPI proj, CombatEntityAPI target, Vector2f point) {
        if (target == null || proj == null || proj.getWeapon() == null) return;
        CombatEngineAPI engine = Global.getCombatEngine();
        float hullDamage = proj.getDamageAmount() * PIERCE_DAMAGE_MULTIPLIER;
        float empDamage = proj.getEmpAmount() * PIERCE_DAMAGE_MULTIPLIER;
        float facing = proj.getFacing();
        float offset = proj.getCollisionRadius() + PROJECTILE_CLEARANCE;
        float distance = target.getCollisionRadius() * PIERCE_RADIUS_MULT + offset;
        Vector2f spawnPoint = MathUtils.getPoint(point, distance, facing);

        ArrayList<Vector2f> hits = new ArrayList<>();
        for (int i = 0; i < PEN_EXPLOSIONS; i++) {
            float radius = distance * (i / PEN_EXPLOSIONS);
            Vector2f hit = MathUtils.getPoint(point, radius, facing);
            if (CollisionUtils.isPointWithinBounds(hit, target)) hits.add(hit);
        }

        if (!hits.isEmpty()) {
            float damagePerHit = hullDamage * PEN_EXPLOSIONS / hits.size();
            for (Vector2f hit : hits) {
                engine.spawnDamagingExplosion(createExplosionSpec(), proj.getSource(), hit);
                engine.applyDamage(target, point, damagePerHit, proj.getDamageType(), empDamage, false, false, proj.getSource());
                if (proj.getSource() != null) spawnPierceArc(engine, proj.getSource(), target, hit, empDamage);
            }
        }

        CombatEntityAPI next = engine.spawnProjectile(proj.getSource(), proj.getWeapon(), proj.getWeapon().getId(),
                spawnPoint, facing, target.getVelocity());
        AoTDGungnirRiftTrail.pierce(engine, proj, next);
        if (hits.isEmpty()) return;
        next.setAngularVelocity(proj.getAngularVelocity());
        next.getVelocity().set(proj.getVelocity());
        next.setFacing(proj.getFacing());
        AoTDGungnirRelicProjCorrector.limitSpeed(next);
    }

    public static void spawnPierceArc(CombatEngineAPI engine, ShipAPI source, CombatEntityAPI target, Vector2f point, float empDamage) {
        EmpArcParams params = new EmpArcParams();
        params.glowSizeMult = 0.8f;
        params.segmentLengthMult = 2f;
        params.flickerRateMult = 1f;
        params.minFadeOutMult = 1.4f;
        engine.spawnEmpArc(source, point, new SimpleEntity(point), target, DamageType.ENERGY, PIERCE_ARC_DAMAGE,
                empDamage, target.getCollisionRadius(), ARC_SOUND, PIERCE_ARC_WIDTH, AoTDGungnirRenderer.GOLD_ARC, Color.WHITE, params);
    }

    public DamagingExplosionSpec createExplosionSpec() {
        return createExplosionSpec(PARTICLE_COUNT, PARTICLE_COLOR, EXPLOSION_COLOR);
    }

    public static DamagingExplosionSpec createExplosionSpec(int particleCount, Color particleColor, Color explosionColor) {
        DamagingExplosionSpec spec = new DamagingExplosionSpec(
                EXPLOSION_DURATION, EXPLOSION_RADIUS, CORE_RADIUS, 0f, 0f,
                CollisionClass.PROJECTILE_FF, CollisionClass.PROJECTILE_FIGHTER,
                MIN_PARTICLE_SIZE, PARTICLE_SIZE_RANGE, PARTICLE_DURATION, particleCount,
                particleColor, explosionColor
        );
        spec.setUseDetailedExplosion(true);
        spec.setDetailedExplosionFlashRadius(CORE_RADIUS);
        spec.setDetailedExplosionFlashDuration(FLASH_DURATION);
        return spec;
    }

    @Override
    public void onFire(DamagingProjectileAPI projectile, WeaponAPI weapon, CombatEngineAPI engine) {
        AoTDGungnirRiftTrail.start(engine, projectile);
        ArrayList<ShipAPI> targets = findPhaseTarget(weapon, engine);
        if (targets == null) return;
        if (weapon.getEffectPlugin() instanceof AoTDRelicEffect effect) {
            effect.initReload(weapon.getShip());
            for (ShipAPI ship : targets) {
                ShipwideAIFlags aiFlags = ship.getAIFlags();
                if (ship.getShield() != null) {
                    aiFlags.setFlag(ShipwideAIFlags.AIFlags.KEEP_SHIELDS_ON, DEFENSE_DURATION);
                }
                if (ship.getPhaseCloak() != null) {
                    if (ship.getPhaseCloak().canBeActivated() && !ship.getPhaseCloak().isActive()) {
                        ship.getPhaseCloak().forceState(ShipSystemAPI.SystemState.IN, INITIAL_PHASE_LEVEL);
                    }
                    aiFlags.setFlag(ShipwideAIFlags.AIFlags.STAY_PHASED, DEFENSE_DURATION);
                }
            }
        }

        for (ShipAPI ship : targets) {
            if (ship.getPhaseCloak() != null) {
                engine.addPlugin(new AoTDGungnirRelicPhaseHit(projectile, ship));
            }
        }
        engine.addPlugin(new AoTDGungnirRelicProjCorrector(projectile));
    }

    public ArrayList<ShipAPI> findPhaseTarget(WeaponAPI weapon, CombatEngineAPI engine) {
        ArrayList<ShipAPI> ships = new ArrayList<>();
        int owner = weapon.getShip().getOwner();
        for (ShipAPI ship : engine.getShips()) {
            if (ship.getOwner() == owner || ship.isHulk() || ship.isFighter()) continue;
            float distance = MathUtils.getDistance(weapon.getLocation(), ship.getLocation()) - ship.getCollisionRadius();
            if (distance > TARGET_RANGE) continue;
            float angle = VectorUtils.getAngle(weapon.getLocation(), ship.getLocation());
            if (Math.abs(angle - weapon.getCurrAngle()) > TARGET_ANGLE) continue;
            ships.add(ship);
        }
        return ships;
    }
}
