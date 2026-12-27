package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.Misc;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.ArrayList;
import java.util.Random;

import static data.kaysaar.aotd.vok.weapons.AoTDShadowLanceRift.*;

public class AoTDShadowLanceCharge extends BaseCombatLayeredRenderingPlugin {
    private static final float[] CONTACT_X = {-13f, -5f, -1f, 7f, 15f};
    private static final float[] CONTACT_Y = {12f, 18f, 6f, 10f, 8f};
    private static final float CONTACT_CHARGE_STEP = 0.2f;
    private static final float FEED_SPEED = 1.5f;
    private static final float FEED_SPEED_BONUS = 2.5f;
    private static final float MIN_ARC_INTERVAL = 0.08f;
    private static final float ARC_INTERVAL_RANGE = 0.12f;
    private static final int ARC_ORIGIN_ATTEMPTS = 16;
    private static final float MIN_ARC_LENGTH = 15f;
    private static final float ARC_SEPARATION_MULT = 0.6f;
    private static final float RENDER_PADDING = 30f;

    private final WeaponAPI weapon;
    private final float fluxLoad;
    private final Random random = new Random();
    private final ArrayList<AoTDShadowLanceFluxArc> arcs = new ArrayList<>();
    private float elapsed;
    private float feedPhase;
    private float nextArc;

    public AoTDShadowLanceCharge(WeaponAPI weapon, float fluxLoad) {
        super(CombatEngineLayers.ABOVE_SHIPS_LAYER);
        this.weapon = weapon;
        this.fluxLoad = fluxLoad;
    }

    @Override
    public void advance(float amount) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine.isPaused() || amount <= 0f || isExpired()) return;
        elapsed += amount;
        float charge = weapon.getChargeLevel();
        feedPhase += amount * (FEED_SPEED + FEED_SPEED_BONUS * charge * charge);
        Vector2f center = weapon.getLocation();
        entity.getLocation().set(center);
        if (fluxLoad <= 0f || (arcs.isEmpty() && elapsed < nextArc)) return;

        FogOfWarAPI fog = engine.getFogOfWar(0);
        if (!engine.getViewport().isNearViewport(center, getRenderRadius()) || (fog != null && !fog.isVisible(center))) {
            arcs.clear();
            return;
        }

        if (elapsed >= nextArc) {
            float interval = MIN_ARC_INTERVAL + ARC_INTERVAL_RANGE * (1f - charge);
            float intervalMult = 1.4f - 0.4f * fluxLoad;
            nextArc = elapsed + interval * intervalMult;
            Vector2f firstOrigin = getArcOrigin(center, null, fog);
            if (firstOrigin != null) {
                arcs.add(new AoTDShadowLanceFluxArc(weapon, firstOrigin, elapsed, fluxLoad));
                Vector2f secondOrigin = getArcOrigin(center, firstOrigin, fog);
                if (secondOrigin != null) arcs.add(new AoTDShadowLanceFluxArc(weapon, secondOrigin, elapsed, fluxLoad));
            }
        }
        for (int i = arcs.size() - 1; i >= 0; i--) {
            AoTDShadowLanceFluxArc arc = arcs.get(i);
            arc.advance(engine, fog, elapsed);
            if (arc.isExpired(elapsed)) arcs.remove(i);
        }
    }

    private Vector2f getArcOrigin(Vector2f center, Vector2f firstOrigin, FogOfWarAPI fog) {
        ShipAPI ship = weapon.getShip();
        float radius = ship.getCollisionRadius();
        boolean hasBounds = ship.getExactBounds() != null;
        for (int i = 0; i < ARC_ORIGIN_ATTEMPTS; i++) {
            Vector2f point = Misc.getPointWithinRadiusUniform(ship.getLocation(), radius, random);
            if (Misc.getDistance(point, center) < MIN_ARC_LENGTH) continue;
            if (firstOrigin != null && Misc.getDistance(point, firstOrigin) < radius * ARC_SEPARATION_MULT) continue;
            if (hasBounds && !ship.isPointInBounds(point)) continue;
            if (fog == null || fog.isVisible(point)) return point;
        }
        return null;
    }

    @Override
    public boolean isExpired() {
        return !weapon.getShip().isAlive() || !weapon.isFiring() || weapon.getChargeLevel() >= 1f
                || !Global.getCombatEngine().isEntityInPlay(weapon.getShip());
    }

    @Override
    public float getRenderRadius() {
        return weapon.getShip().getCollisionRadius() * 2f + RENDER_PADDING;
    }

    @Override
    public void render(CombatEngineLayers layer, ViewportAPI viewport) {
        if (isExpired() || viewport.getAlphaMult() <= 0f) return;
        Vector2f center = weapon.getLocation();
        FogOfWarAPI fog = Global.getCombatEngine().getFogOfWar(0);
        if (fog != null && !fog.isVisible(center)) return;
        float charge = weapon.getChargeLevel();
        float alpha = viewport.getAlphaMult() * Math.min(1f, elapsed * 8f);
        double angle = Math.toRadians(weapon.getCurrAngle());
        AoTDShadowLanceRift fx = new AoTDShadowLanceRift(center.x, center.y, (float) Math.cos(angle), (float) Math.sin(angle));
        Vector2f muzzle = weapon.getFirePoint(0);
        float lens = (muzzle.x - center.x) * fx.dx + (muzzle.y - center.y) * fx.dy;
        AoTDShadowLanceRift.begin();
        try {
            GL11.glBegin(GL11.GL_TRIANGLES);
            for (int i = 0; i < CONTACT_X.length; i++) {
                float contactCharge = charge - i * CONTACT_CHARGE_STEP;
                if (contactCharge <= 0f) break;
                float power = Math.min(1f, contactCharge * 8f);
                float contactAlpha = alpha * power;
                float x = CONTACT_X[i];
                for (int side = -1; side <= 1; side += 2) {
                    float y = side * CONTACT_Y[i];
                    fx.flare(x, y, 6f, 4f, OVERLOAD, contactAlpha);
                    fx.flare(x, y, 3f, 1.5f, LIGHTNING, contactAlpha);
                    fx.flare(x, y, 2f, 1f, Color.WHITE, contactAlpha * (1f - power));
                    float phase = feedPhase + i * 0.4f + (side > 0 ? 0.25f : 0f);
                    renderFeed(fx, x, y, lens, phase, contactAlpha);
                }
            }
            fx.renderLens(lens, charge, alpha);
            float pulse = 0f;
            for (AoTDShadowLanceFluxArc arc : arcs) {
                pulse += arc.getLensPulse(elapsed);
            }
            if (pulse > 0f) {
                float light = viewport.getAlphaMult() * Math.min(1f, 0.75f * pulse);
                fx.flare(lens, 0f, 14f, 15f, OVERLOAD, light);
                fx.flare(lens, 0f, 5f, 11f, LIGHTNING, light);
            }
            GL11.glEnd();
        } finally {
            GL11.glPopAttrib();
        }
    }

    private void renderFeed(AoTDShadowLanceRift fx, float x, float y, float lens, float phase, float alpha) {
        for (int i = 0; i < 2; i++) {
            float t = (phase + i * 0.5f) % 1f;
            float travel = t * (0.5f + 0.5f * t);
            float along = x + (lens - x) * travel;
            float across = y * (1f - travel);
            float light = alpha * Math.min(1f, t * 5f) * (1f - t * t);
            fx.flare(along, across, 3f, 2.5f, LIGHTNING, light);
            float coreAlpha = light * (0.4f + 0.3f * fluxLoad);
            fx.flare(along, across, 1.5f, 1f, Color.WHITE, coreAlpha);
            float tail = along + (x - lens) * 0.2f;
            float offset = across + y * 0.2f;
            fx.vertex(along, across, OVERLOAD, light);
            fx.vertex(tail - y * 0.05f, offset + (x - lens) * 0.05f, GLOW, 0f);
            fx.vertex(tail + y * 0.05f, offset - (x - lens) * 0.05f, GLOW, 0f);
        }
    }
}
