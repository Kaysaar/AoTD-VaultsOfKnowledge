package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.impl.combat.NegativeExplosionVisual;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.CollisionUtils;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.EnumSet;

import static data.kaysaar.aotd.vok.weapons.AoTDGungnirRenderer.*;

public class AoTDGungnirRiftImpact extends NegativeExplosionVisual {
    private static final float HULL_CLEARANCE = 20f;
    private static final float MIN_PIERCE_DISTANCE = 10f;

    private static final float SHIELD_FLASH_SIZE = 95f;
    private static final float ENTRY_FLASH_SIZE = 65f;
    private static final float EXIT_FLASH_SIZE = 100f;
    private static final float FLASH_DURATION = 0.15f;
    private static final float CORE_BRIGHTNESS = 1f;
    private static final float ENTRY_GLOW_SIZE = 95f;
    private static final float EXIT_GLOW_SIZE = 145f;
    private static final float GLOW_DURATION = 0.3f;
    private static final float GLOW_BRIGHTNESS = 0.8f;

    private static final int ENTRY_SPARKS = 7;
    private static final int EXIT_SPARKS = 15;
    private static final float ENTRY_SPREAD = 50f;
    private static final float EXIT_SPREAD = 22f;
    private static final float ENTRY_SPEED_MULT = 0.45f;
    private static final float MIN_SPARK_SPEED = 300f;
    private static final float MAX_SPARK_SPEED = 850f;
    private static final float MIN_SPARK_DURATION = 0.2f;
    private static final float MAX_SPARK_DURATION = 0.4f;
    private static final float MIN_SPARK_SIZE = 5f;
    private static final float MAX_SPARK_SIZE = 10f;
    private static final int TRAIL_PARTICLES = 3;
    private static final float TRAIL_SPEED_LOSS = 0.07f;
    private static final float TRAIL_SIZE_MULT = 1.5f;

    private static final int DEBRIS_COUNT = 9;
    private static final float DEBRIS_SPREAD = 55f;
    private static final float MIN_DEBRIS_SPEED = 120f;
    private static final float DEBRIS_SPEED_RANGE = 210f;
    private static final float MAX_DEBRIS_ROTATION = 720f;

    public AoTDGungnirRiftImpact(NEParams params) {
        super(params);
    }

    private static boolean isVisible(CombatEngineAPI engine, Vector2f point) {
        FogOfWarAPI fog = engine.getFogOfWar(0);
        return (fog == null || fog.isVisible(point)) && engine.getViewport().isNearViewport(point, AoTDGungnirImpactWave.MAX_RENDER_RADIUS);
    }

    public static void spawnShieldHit(CombatEngineAPI engine, ShipAPI target, Vector2f point) {
        ShieldAPI shield = target.getShield();
        if (shield == null || shield.isSkipRendering() || shield.getRadius() <= 0f || !isVisible(engine, point)) return;
        engine.addLayeredRenderingPlugin(new AoTDGungnirImpactWave(shield, point));
        engine.addHitParticle(point, target.getVelocity(), SHIELD_FLASH_SIZE, CORE_BRIGHTNESS, FLASH_DURATION, CORE);
    }

    public static void spawnPierce(CombatEngineAPI engine, ShipAPI target, Vector2f entry, float facing) {
        float radius = target.getCollisionRadius();
        Vector2f beyond = MathUtils.getPoint(entry, radius * 2f + HULL_CLEARANCE, facing);
        BoundsAPI bounds = target.getExactBounds();
        Vector2f exit;
        if (bounds != null) {
            bounds.update(target.getLocation(), target.getFacing());
            exit = CollisionUtils.getCollisionPoint(beyond, entry, target);
        } else {
            exit = Misc.intersectSegmentAndCircle(beyond, entry, target.getLocation(), radius);
        }
        spawnPierce(engine, target, entry, exit, facing);
    }

    public static void spawnPierce(CombatEngineAPI engine, ShipAPI target, Vector2f entry, Vector2f exit, float facing) {
        Vector2f velocity = target.getVelocity();
        spawnBurst(engine, entry, velocity, facing + 180f, false);
        if (exit != null && Misc.getDistance(entry, exit) > MIN_PIERCE_DISTANCE) {
            spawnBurst(engine, exit, velocity, facing, true);
        }
    }

    private static void spawnBurst(CombatEngineAPI engine, Vector2f point, Vector2f velocity, float facing, boolean exit) {
        if (!isVisible(engine, point)) return;
        engine.addLayeredRenderingPlugin(new AoTDGungnirImpactWave(point, velocity, facing, exit));
        float flashSize = exit ? EXIT_FLASH_SIZE : ENTRY_FLASH_SIZE;
        float glowSize = exit ? EXIT_GLOW_SIZE : ENTRY_GLOW_SIZE;
        Color glow = exit ? GOLD : RIM;
        engine.addHitParticle(point, velocity, flashSize, CORE_BRIGHTNESS, FLASH_DURATION, CORE);
        engine.addSmoothParticle(point, velocity, glowSize, GLOW_BRIGHTNESS, GLOW_DURATION, glow);
        if (exit) {
            engine.spawnDebrisSmall(point, velocity, DEBRIS_COUNT, facing, DEBRIS_SPREAD,
                    MIN_DEBRIS_SPEED, DEBRIS_SPEED_RANGE, MAX_DEBRIS_ROTATION);
        }

        int count = exit ? EXIT_SPARKS : ENTRY_SPARKS;
        float spread = exit ? EXIT_SPREAD : ENTRY_SPREAD;
        float speedMult = exit ? 1f : ENTRY_SPEED_MULT;
        for (int i = 0; i < count; i++) {
            float angle = facing + MathUtils.getRandomNumberInRange(-spread, spread);
            float speed = MathUtils.getRandomNumberInRange(MIN_SPARK_SPEED, MAX_SPARK_SPEED) * speedMult;
            float duration = MathUtils.getRandomNumberInRange(MIN_SPARK_DURATION, MAX_SPARK_DURATION);
            float size = MathUtils.getRandomNumberInRange(MIN_SPARK_SIZE, MAX_SPARK_SIZE);
            Vector2f sparkVelocity = MathUtils.getPoint(velocity, speed, angle);
            engine.addHitParticle(point, sparkVelocity, size, CORE_BRIGHTNESS, duration, CORE);
            for (int j = 1; j <= TRAIL_PARTICLES; j++) {
                float trailSpeed = speed * (1f - j * TRAIL_SPEED_LOSS);
                Vector2f trailVelocity = MathUtils.getPoint(velocity, trailSpeed, angle);
                engine.addSmoothParticle(point, trailVelocity, size * TRAIL_SIZE_MULT, GLOW_BRIGHTNESS / j, duration, glow);
            }
        }
    }

    @Override
    public EnumSet<CombatEngineLayers> getActiveLayers() {
        return EnumSet.of(CombatEngineLayers.UNDER_SHIPS_LAYER);
    }

    @Override
    public void render(CombatEngineLayers layer, ViewportAPI viewport) {
        super.render(CombatEngineLayers.ABOVE_PARTICLES_LOWER, viewport);
        super.render(CombatEngineLayers.ABOVE_PARTICLES, viewport);
    }
}
