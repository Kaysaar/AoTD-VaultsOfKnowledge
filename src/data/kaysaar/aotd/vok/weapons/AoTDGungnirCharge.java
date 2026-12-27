package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SoundAPI;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;

import static data.kaysaar.aotd.vok.weapons.AoTDGungnirRenderer.*;

public class AoTDGungnirCharge extends BaseCombatLayeredRenderingPlugin {
    private static final float BARREL_START = -12f;
    private static final float BARREL_END = 38f;
    private static final float RAIL_OFFSET = 6f;
    private static final float RENDER_RADIUS = 200f;
    private static final float FADE_OUT = 0.15f;
    private static final float FOCUS_START = 0.4f;
    private static final float FOCUS_RANGE = 0.6f;
    private static final float LOCK_START = 0.85f;
    private static final float LOCK_RANGE = 0.15f;
    private static final float FOCUS_LENGTH = 95f;
    private static final float FLASH_LENGTH = 85f;
    private static final float FLASH_HEIGHT = 15f;

    private static final int SPARKS_PER_RAIL = 3;
    private static final float SPARK_TRAVEL = 105f;
    private static final float SPARK_RADIUS = 7f;
    private static final float SPARK_GROWTH = 10f;
    private static final float SPARK_HEIGHT = 2f;

    private static final float FIRST_ARC_CHARGE = 0.05f;
    private static final float DOUBLE_ARC_CHARGE = 0.65f;
    private static final float MIN_ARC_STEP = 0.025f;
    private static final float ARC_STEP_RANGE = 0.05f;
    private static final float MIN_ARC_LENGTH = 5f;
    private static final float MIN_ARC_WIDTH = 4f;
    private static final float MAX_ARC_WIDTH = 10f;
    private static final float ARC_VIEW_RADIUS = 500f;

    private final WeaponAPI weapon;
    private final Vector2f mount = new Vector2f();
    private SoundAPI sound;
    private float level;
    private float angle;
    private float fade;
    private float nextArcCharge = FIRST_ARC_CHARGE;
    private boolean finished;
    private boolean fired;

    public AoTDGungnirCharge(WeaponAPI weapon) {
        super(CombatEngineLayers.ABOVE_SHIPS_LAYER);
        this.weapon = weapon;
    }

    @Override
    public void init(CombatEntityAPI entity) {
        super.init(entity);
        trackMuzzle();
        sound = Global.getSoundPlayer().playSound("RelicCharge", 1f, 1f, entity.getLocation(), new Vector2f());
    }

    private void trackMuzzle() {
        entity.getLocation().set(weapon.getFirePoint(0));
        mount.set(weapon.getLocation());
        angle = weapon.getCurrAngle();
        level = Math.max(level, weapon.getChargeLevel());
    }

    public void finish(boolean fired) {
        if (finished) return;
        finished = true;
        this.fired = fired;
        if (fired) {
            trackMuzzle();
            spawnArc(Global.getCombatEngine());
            spawnArc(Global.getCombatEngine());
        }
        cleanup();
    }

    @Override
    public void cleanup() {
        if (sound != null) {
            sound.stop();
            sound = null;
        }
    }

    @Override
    public void advance(float amount) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine.isPaused() || amount <= 0f) return;
        if (!finished && (!weapon.getShip().isAlive() || !engine.isEntityInPlay(weapon.getShip()))) {
            finish(false);
        }
        if (finished) {
            fade += amount / FADE_OUT;
            return;
        }
        trackMuzzle();
        if (level >= nextArcCharge) {
            spawnArc(engine);
            if (nextArcCharge >= DOUBLE_ARC_CHARGE) spawnArc(engine);
            nextArcCharge += MIN_ARC_STEP + (1f - nextArcCharge) * ARC_STEP_RANGE;
        }
        if (sound != null) sound.setLocation(entity.getLocation().x, entity.getLocation().y);
    }

    private void spawnArc(CombatEngineAPI engine) {
        ShipAPI ship = weapon.getShip();
        FogOfWarAPI fog = engine.getFogOfWar(0);
        if (!ship.isAlive() || (fog != null && !fog.isVisible(mount))) return;
        if (!engine.getViewport().isNearViewport(mount, ARC_VIEW_RADIUS)) return;
        Vector2f from = weapon.getFirePoint(0);
        Vector2f to = AoTDCombatUtils.getRandomPointInShipCollisionBounds(ship);
        if (to == null || !AoTDCombatUtils.isPointInShipBounds(ship, to)) {
            to = new Vector2f(ship.getLocation());
        }
        if (Misc.getDistance(from, to) < MIN_ARC_LENGTH) return;
        float width = MathUtils.getRandomNumberInRange(MIN_ARC_WIDTH, MAX_ARC_WIDTH);
        engine.spawnEmpArcVisual(from, ship, to, null, width, GOLD_ARC, Color.white);
    }

    @Override
    public boolean isExpired() {
        return fade >= 1f;
    }

    @Override
    public float getRenderRadius() {
        return RENDER_RADIUS;
    }

    @Override
    public void render(CombatEngineLayers layer, ViewportAPI viewport) {
        if (isExpired() || viewport.getAlphaMult() <= 0f) return;
        Vector2f point = finished ? mount : weapon.getLocation();
        FogOfWarAPI fog = Global.getCombatEngine().getFogOfWar(0);
        if (fog != null && !fog.isVisible(point)) return;
        double facing = Math.toRadians(finished ? angle : weapon.getCurrAngle());
        AoTDGungnirRenderer fx = new AoTDGungnirRenderer(point.x, point.y, (float) Math.cos(facing), (float) Math.sin(facing));
        float alpha = viewport.getAlphaMult() * (1f - fade);
        AoTDGungnirRenderer.begin();
        try {
            GL11.glBegin(GL11.GL_TRIANGLES);
            if (fired) {
                fx.flare(BARREL_END, 0f, FLASH_LENGTH, FLASH_HEIGHT, CORE, alpha);
                fx.flare(BARREL_END, 0f, 9f, 32f, Color.WHITE, alpha);
            } else {
                renderRails(fx, alpha);
            }
            GL11.glEnd();
        } finally {
            GL11.glPopAttrib();
        }
    }

    private void renderRails(AoTDGungnirRenderer fx, float alpha) {
        float power = Math.min(1f, level * 2f);
        float focus = Math.max(0f, (level - FOCUS_START) / FOCUS_RANGE);
        float lock = Math.max(0f, (level - LOCK_START) / LOCK_RANGE);
        float pulse = (level * 3f + level * level * 4f) % 1f;
        float contact = BARREL_START + (BARREL_END - BARREL_START) * pulse;
        float sparkRadius = SPARK_RADIUS + SPARK_GROWTH * focus;
        for (int side = -1; side <= 1; side += 2) {
            float rail = side * RAIL_OFFSET;
            fx.flare(12f, rail, 27f, 4f, GOLD, power * alpha);
            fx.flare(contact, rail, 14f, 3f, CORE, power * alpha * (1f - lock));
            fx.flare(BARREL_END, rail, 10f, 4f, CORE, level * alpha);
            float across = side * (1f - lock) * 10f;
            fx.vertex(BARREL_END, rail, ICE, alpha * focus);
            fx.vertex(BARREL_END, 0f, VIOLET, 0f);
            fx.vertex(BARREL_END + FOCUS_LENGTH * focus, across, VIOLET, 0f);
            for (int i = 0; i < SPARKS_PER_RAIL; i++) {
                float phase = (float) i / SPARKS_PER_RAIL;
                float progress = (level * (2f + i * 0.5f) + level * level * 2f + phase + side * 0.1f + 1f) % 1f;
                float remaining = 1f - progress;
                float x = BARREL_END + SPARK_TRAVEL * remaining;
                float y = side * (RAIL_OFFSET + remaining * (8f + 4f * i)) * (1f - lock);
                float brightness = power * alpha * progress * remaining * 3f * (1f - lock);
                fx.flare(x, y, sparkRadius, SPARK_HEIGHT, i % 2 == 0 ? RIM : CORE, brightness);
            }
        }
        fx.flare(15f + 23f * focus, 0f, 20f, 2f, ICE, power * alpha);
        fx.flare(BARREL_END, 0f, 32f, 12f, VIOLET, focus * alpha);
        fx.flare(BARREL_END, 0f, 20f + 48f * lock, 3f, CORE, focus * alpha);
        fx.flare(BARREL_END, 0f, 3f, 16f, Color.WHITE, lock * alpha);
    }
}
