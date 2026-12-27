package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.EmpArcEntityAPI.EmpArcParams;
import com.fs.starfarer.api.impl.combat.NegativeExplosionVisual.NEParams;
import com.fs.starfarer.api.impl.combat.RiftCascadeMineExplosion;
import com.fs.starfarer.api.impl.combat.dweller.DarkenedGazeSystemScript;
import com.fs.starfarer.api.impl.combat.dweller.RiftLightningEffect;
import com.fs.starfarer.api.loading.DamagingExplosionSpec;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.combat.CombatUtils;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;

import static data.kaysaar.aotd.vok.weapons.AoTDShadowLanceRift.*;

public class AoTDShadowLanceBeamEffect implements BeamEffectPlugin {

    public static float RIFT_DAMAGE = 200f;
    public static float DAMAGE_MULT_NORMAL_WEAPON = 0.5f;
    private static final float MIN_RIFT_INTERVAL = 0.2f;
    private static final float MAX_RIFT_INTERVAL = 0.3f;
    private static final float NORMAL_RIFT_TIMEOUT = 0.5f;
    private static final float SYSTEM_RIFT_TIMEOUT = 1f;
    private static final float RIFT_SPAWN_THRESHOLD = 0.8f;
    private static final float RIFT_RANGE_FRACTION = 0.9f;
    private static final float LENGTH_TOLERANCE = 2f;
    private static final float IMPACT_RIFT_RADIUS = 23f;
    private static final float MISS_RIFT_RADIUS = 9f;
    private static final float RIFT_THICKNESS = 22f;
    private static final float RIFT_FADE_IN = 0.03f;
    private static final float RIFT_FADE_OUT = 0.35f;

    private static final float MIN_LIGHTNING_INTERVAL = 0.1f;
    private static final float MAX_LIGHTNING_INTERVAL = 1f;
    private static final float MIN_LIGHTNING_DISTANCE = 100f;
    private static final float LIGHTNING_THRESHOLD = 0.5f;
    private static final float LIGHTNING_WIDTH = 32f;
    private static final float LIGHTNING_CORE_WIDTH = 5f;
    private static final float MIN_LIGHTNING_DURATION = 0.05f;
    private static final float BRIGHT_SPOT_LENGTH = 300f;
    private static final float MAX_BRIGHT_SPOT_FRACTION = 0.33f;

    private static final float EXPLOSION_DURATION = 0.1f;
    private static final float EXPLOSION_RADIUS = 75f;
    private static final float EXPLOSION_CORE_RADIUS = 50f;
    private static final float MIN_PARTICLE_SIZE = 3f;
    private static final float PARTICLE_SIZE_RANGE = 3f;
    private static final float PARTICLE_DURATION = 0.5f;
    private static final int PARTICLE_COUNT = 0;
    private static final Color PARTICLE_COLOR = new Color(255, 255, 255, 0);
    private static final Color EXPLOSION_COLOR = new Color(255, 100, 100, 0);

    private static final float TARGET_RANGE = 500f;
    private static final float MIN_FLUX_CAPACITY_MULT = 3f;
    private static final float FLUX_SPIKE_FRACTION = 0.3f;

    protected IntervalUtil fireInterval = new IntervalUtil(MIN_RIFT_INTERVAL, MAX_RIFT_INTERVAL);
    private final IntervalUtil lightningInterval = new IntervalUtil(MIN_LIGHTNING_INTERVAL, MAX_LIGHTNING_INTERVAL);
    private AoTDShadowLanceRenderer renderer;
    protected boolean hadDamageTargetPrev = false;
    protected boolean lengthChangedPrev = false;
    protected float sinceRiftSpawn = 0f;
    protected Vector2f prevTo = null;
    protected Vector2f prevFrom = null;
    private boolean spawnedExplosion;
    private boolean fluxSpikeApplied;

    public AoTDShadowLanceBeamEffect() {
        fireInterval.randomize();
    }

    @Override
    public void advance(float amount, CombatEngineAPI engine, BeamAPI beam) {
        if (beam.getSource() == null || beam.getWeapon() == null || !beam.getWeapon().getShip().isAlive()) {
            return;
        }

        if (renderer == null || renderer.isExpired()) {
            float load = beam.getWeapon().getEffectPlugin() instanceof AoTDShadowLanceVFXEffect effect
                    ? effect.getFluxLoad() : 0f;
            renderer = new AoTDShadowLanceRenderer(beam, load);
            engine.addLayeredRenderingPlugin(renderer).getLocation().set(beam.getFrom());
        }

        boolean normalWeaponMode = !beam.getSource().hasTag(DarkenedGazeSystemScript.DARKENED_GAZE_SYSTEM_TAG);
        boolean primary = normalWeaponMode || beam.getWeapon().getCustom() == DarkenedGazeSystemScript.DARKENED_GAZE_PRIMARY_WEAPON_TAG;

        sinceRiftSpawn += amount;

        float maxRange = beam.getWeapon().getRange();
        Vector2f from = beam.getFrom();
        Vector2f to = beam.getRayEndPrevFrame();
        Vector2f currentEnd = beam.getTo();
        float length = Misc.getDistance(from, to);
        float currentLength = Misc.getDistance(from, currentEnd);

        if (currentLength < length) {
            to = currentEnd;
            length = currentLength;
        }

        boolean hasDamageTarget = beam.getDamageTarget() != null;
        boolean newImpact = hasDamageTarget && !hadDamageTargetPrev;
        if (newImpact) renderer.impact();
        boolean lengthChanged = prevTo == null || Math.abs(Misc.getDistance(prevFrom, prevTo) - length) > LENGTH_TOLERANCE;

        boolean forceRiftSpawn = primary && (newImpact || (!lengthChanged && lengthChangedPrev));

        lengthChangedPrev = lengthChanged;
        hadDamageTargetPrev = hasDamageTarget;
        prevFrom = new Vector2f(from);
        prevTo = new Vector2f(to);

        fireInterval.advance(amount);
        if (fireInterval.intervalElapsed() || forceRiftSpawn) {
            if (!hasDamageTarget && length < maxRange * RIFT_RANGE_FRACTION) {
                return;
            }
            if (beam.getBrightness() < 1f) {
                return;
            }

            spawnedExplosion = false;
            float riftTimeout = normalWeaponMode ? NORMAL_RIFT_TIMEOUT : SYSTEM_RIFT_TIMEOUT;
            if ((float) Math.random() > RIFT_SPAWN_THRESHOLD || forceRiftSpawn || (primary && sinceRiftSpawn > riftTimeout)) {
                float damageMult = normalWeaponMode ? DAMAGE_MULT_NORMAL_WEAPON : 1f;
                spawnRift(engine, beam.getSource(), to, damageMult, hasDamageTarget);
                spawnedExplosion = true;
                sinceRiftSpawn = 0f;
            }
        }

        lightningInterval.advance(amount);
        boolean lightning = lightningInterval.intervalElapsed() && length > MIN_LIGHTNING_DISTANCE
                && ((float) Math.random() > LIGHTNING_THRESHOLD || (normalWeaponMode && spawnedExplosion));
        if (primary || lightning) {
            Vector2f midpoint = Vector2f.add(from, to, new Vector2f());
            midpoint.scale(0.5f);
            if (lightning) {
                spawnLightning(engine, beam, from, to, length);
                Global.getSoundPlayer().playSound("abyssal_glare_lightning", 1f, 1f, midpoint, new Vector2f());
            }
            if (primary) {
                String sound = normalWeaponMode ? "abyssal_glare_loop" : "darkened_gaze_loop";
                Global.getSoundPlayer().playLoop(sound, beam.getSource(), 1f, beam.getBrightness(),
                        midpoint, beam.getSource().getVelocity());
            }
        }

        beam.getDamage().setForceHardFlux(true);
        if (!fluxSpikeApplied && beam.getWeapon().getChargeLevel() == 1f && beam.getDamageTarget() != null) {
            fluxSpikeApplied = true;
            applyFluxSpike(beam);
        }
    }

    private void spawnRift(CombatEngineAPI engine, ShipAPI source, Vector2f point, float damageMult, boolean hit) {
        DamagingProjectileAPI explosion = engine.spawnDamagingExplosion(createExplosionSpec(damageMult), source, point);
        if (hit) renderer.impact();
        float radius = hit ? IMPACT_RIFT_RADIUS : MISS_RIFT_RADIUS;
        NEParams rift = RiftCascadeMineExplosion.createStandardRiftParams(GLOW, radius);
        rift.noiseMult = 6f;
        rift.thickness = RIFT_THICKNESS;
        rift.fadeIn = RIFT_FADE_IN;
        rift.fadeOut = RIFT_FADE_OUT;
        rift.spawnHitGlowAt = 1f;
        rift.hitGlowSizeMult = 0.4f;
        rift.underglow = null;
        rift.numRiftsToSpawn = 1;
        RiftCascadeMineExplosion.spawnStandardRift(explosion, rift);
    }

    private void spawnLightning(CombatEngineAPI engine, BeamAPI beam, Vector2f from, Vector2f to, float length) {
        EmpArcParams params = new EmpArcParams();
        params.segmentLengthMult = 2f;
        params.zigZagReductionFactor = 0.15f;
        params.flickerRateMult = 0.5f;
        float fraction = Math.min(MAX_BRIGHT_SPOT_FRACTION, BRIGHT_SPOT_LENGTH / length);
        params.brightSpotFullFraction = fraction;
        params.brightSpotFadeFraction = fraction;
        params.movementDurOverride = Math.max(MIN_LIGHTNING_DURATION, length / RiftLightningEffect.RIFT_LIGHTNING_SPEED);
        EmpArcEntityAPI arc = engine.spawnEmpArcVisual(from, beam.getSource(), to, beam.getDamageTarget(),
                LIGHTNING_WIDTH, LIGHTNING, Color.WHITE, params);
        arc.setCoreWidthOverride(LIGHTNING_CORE_WIDTH);
        arc.setRenderGlowAtStart(false);
        arc.setSingleFlickerMode(true);
    }

    private void applyFluxSpike(BeamAPI beam) {
        float fluxThreshold = beam.getWeapon().getDamage().getDamage() * MIN_FLUX_CAPACITY_MULT;
        for (ShipAPI target : CombatUtils.getShipsWithinRange(beam.getTo(), TARGET_RANGE)) {
            float maxFlux = target.getMaxFlux();
            if (maxFlux > fluxThreshold) {
                target.getFluxTracker().increaseFlux(maxFlux * FLUX_SPIKE_FRACTION, true);
            }
        }
    }

    public DamagingExplosionSpec createExplosionSpec(float damageMult) {
        float damage = RIFT_DAMAGE * damageMult;
        DamagingExplosionSpec spec = new DamagingExplosionSpec(
                EXPLOSION_DURATION, EXPLOSION_RADIUS, EXPLOSION_CORE_RADIUS,
                damage, damage / 2f, CollisionClass.PROJECTILE_FF, CollisionClass.PROJECTILE_FIGHTER,
                MIN_PARTICLE_SIZE, PARTICLE_SIZE_RANGE, PARTICLE_DURATION, PARTICLE_COUNT,
                PARTICLE_COLOR, EXPLOSION_COLOR
        );

        spec.setDamageType(DamageType.ENERGY);
        spec.setUseDetailedExplosion(false);
        spec.setSoundSetId("abyssal_glare_explosion");
        spec.setSoundVolume(damageMult);
        return spec;
    }
}
