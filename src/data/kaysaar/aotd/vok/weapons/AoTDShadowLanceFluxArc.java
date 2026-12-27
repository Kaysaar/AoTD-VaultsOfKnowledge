package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.EmpArcEntityAPI.EmpArcParams;
import com.fs.starfarer.api.util.Misc;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;

import static data.kaysaar.aotd.vok.weapons.AoTDShadowLanceRift.*;

public class AoTDShadowLanceFluxArc {
    private static final Color DEFAULT_VENT_FRINGE = new Color(125, 0, 155);
    private static final int MIN_SECTIONS = 3;
    private static final int MAX_SECTIONS = 6;
    private static final float SECTION_LENGTH = 30f;
    private static final float ARC_SPEED = 2000f;
    private static final float BASE_DURATION = 0.1f;
    private static final float MAX_DURATION = 0.22f;
    private static final float CHARGE_DURATION_REDUCTION = 0.35f;
    private static final float PULSE_DURATION = 0.1f;

    private static final float ARC_WIDTH = 5f;
    private static final float ARC_WIDTH_BONUS = 4f;
    private static final float CORE_WIDTH = 2f;
    private static final float PARTICLE_SIZE = 6f;
    private static final float PARTICLE_SIZE_BONUS = 3f;
    private static final float PARTICLE_BRIGHTNESS = 0.9f;

    private final WeaponAPI weapon;
    private final float fluxLoad;
    private final Vector2f offset;
    private final float initialFacing;
    private final Color fringe;
    private final Color core;
    private final int sectionCount;
    private final float sectionInterval;
    private float nextSection;
    private float arrivalTime = -1f;
    private int sectionIndex;

    public AoTDShadowLanceFluxArc(WeaponAPI weapon, Vector2f from, float elapsed, float fluxLoad) {
        this.weapon = weapon;
        this.fluxLoad = fluxLoad;
        ShipAPI ship = weapon.getShip();
        offset = Vector2f.sub(from, weapon.getLocation(), null);
        initialFacing = ship.getFacing();
        fringe = ship.getVentFringeColor() == null ? DEFAULT_VENT_FRINGE : ship.getVentFringeColor();
        core = ship.getVentCoreColor() == null ? Color.WHITE : ship.getVentCoreColor();
        float distance = offset.length();
        int sections = (int) Math.ceil(distance / SECTION_LENGTH);
        sectionCount = Math.max(MIN_SECTIONS, Math.min(MAX_SECTIONS, sections));
        float duration = Math.min(MAX_DURATION, BASE_DURATION + distance / ARC_SPEED);
        duration *= 1f - CHARGE_DURATION_REDUCTION * weapon.getChargeLevel();
        sectionInterval = duration / (sectionCount + 1);
        nextSection = elapsed;
    }

    public void advance(CombatEngineAPI engine, FogOfWarAPI fog, float elapsed) {
        if (sectionIndex >= sectionCount || elapsed < nextSection) return;
        Vector2f center = weapon.getLocation();
        Vector2f origin = Misc.rotateAroundOrigin(offset, weapon.getShip().getFacing() - initialFacing);
        Vector2f.add(origin, center, origin);
        Vector2f from = Misc.interpolateVector(origin, center, (float) sectionIndex / sectionCount);
        while (sectionIndex < sectionCount && elapsed >= nextSection) {
            float progress = (float) sectionIndex / (sectionCount - 1);
            float colorBlend = progress * progress * (3f - 2f * progress);
            sectionIndex++;
            nextSection += sectionInterval;
            boolean lastSection = sectionIndex == sectionCount;
            Vector2f to = lastSection ? center : Misc.interpolateVector(origin, center, (float) sectionIndex / sectionCount);
            if (fog == null || (fog.isVisible(from) && fog.isVisible(to))) {
                float duration = spawnSection(engine, from, to, colorBlend);
                if (lastSection) arrivalTime = elapsed + duration;
            }
            from = to;
        }
    }

    private float spawnSection(CombatEngineAPI engine, Vector2f from, Vector2f to, float colorBlend) {
        ShipAPI ship = weapon.getShip();
        Color fringeColor = Misc.interpolateColor(fringe, OVERLOAD, colorBlend);
        Color coreColor = Misc.interpolateColor(core, LIGHTNING, colorBlend);
        float width = ARC_WIDTH + ARC_WIDTH_BONUS * fluxLoad;
        EmpArcParams params = new EmpArcParams();
        params.zigZagReductionFactor = 0.25f;
        params.maxZigZagMult = 0.6f - 0.35f * weapon.getChargeLevel();
        params.movementDurOverride = sectionInterval * (sectionCount - sectionIndex + 2f);
        params.movementDurMax = params.movementDurOverride;
        params.flamesOutMissiles = false;
        params.brightSpotFullFraction = 0.5f;
        params.brightSpotFadeFraction = 0.5f;
        params.nonBrightSpotMinBrightness = 0.6f;
        EmpArcEntityAPI arc = engine.spawnEmpArcVisual(from, ship, to, ship, width, fringeColor, coreColor, params);
        arc.setRenderGlowAtStart(false);
        arc.setRenderGlowAtEnd(false);
        arc.setCoreWidthOverride(CORE_WIDTH + fluxLoad);
        arc.setSingleFlickerMode(true);

        float particleSize = PARTICLE_SIZE + PARTICLE_SIZE_BONUS * fluxLoad;
        float duration = sectionIndex == sectionCount ? params.movementDurOverride : sectionInterval;
        Vector2f velocity = Vector2f.sub(to, from, null);
        velocity.scale(1f / duration);
        Vector2f.add(velocity, ship.getVelocity(), velocity);
        engine.addSmoothParticle(from, velocity, particleSize, PARTICLE_BRIGHTNESS, duration, fringeColor);
        return duration;
    }

    public float getLensPulse(float elapsed) {
        if (arrivalTime < 0f || elapsed < arrivalTime) return 0f;
        float fade = Math.max(0f, 1f - (elapsed - arrivalTime) / PULSE_DURATION);
        return fade * fade;
    }

    public boolean isExpired(float elapsed) {
        return sectionIndex >= sectionCount && (arrivalTime < 0f || elapsed >= arrivalTime + PULSE_DURATION);
    }
}
