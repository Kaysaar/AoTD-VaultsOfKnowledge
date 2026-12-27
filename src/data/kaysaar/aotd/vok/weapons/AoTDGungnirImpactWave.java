package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;

import static data.kaysaar.aotd.vok.weapons.AoTDGungnirRenderer.*;

public class AoTDGungnirImpactWave extends BaseCombatLayeredRenderingPlugin {
    public static final float MAX_RENDER_RADIUS = 450f;
    private static final float HULL_RENDER_RADIUS = 250f;
    private static final float SHIELD_DURATION = 0.55f;
    private static final float SHIELD_TRAVEL = 360f;
    private static final float MAX_SHIELD_SPAN = 105f;
    private static final float MAX_SHIELD_WIDTH = 28f;
    private static final float SHIELD_WIDTH_MULT = 0.2f;
    private static final float ECHO_SPAN_MULT = 0.75f;
    private static final float ECHO_WIDTH_MULT = 0.45f;
    private static final float ECHO_ALPHA_MULT = 0.8f;

    private static final float HULL_SPAN = 85f;
    private static final float ENTRY_DURATION = 0.22f;
    private static final float EXIT_DURATION = 0.32f;
    private static final float ENTRY_RADIUS = 95f;
    private static final float EXIT_RADIUS = 175f;
    private static final int MIN_ARC_SEGMENTS = 16;

    private final ShieldAPI shield;
    private final Vector2f origin;
    private final Vector2f velocity;
    private final Vector2f direction;
    private final float duration;
    private final boolean exit;
    private final float radius;
    private final float left;
    private final float right;
    private float elapsed;

    public AoTDGungnirImpactWave(ShieldAPI shield, Vector2f point) {
        super(CombatEngineLayers.ABOVE_PARTICLES);
        this.shield = shield;
        exit = false;
        origin = new Vector2f(point);
        velocity = new Vector2f();
        float facing = VectorUtils.getAngle(shield.getLocation(), point);
        direction = Misc.getUnitVectorAtDegreeAngle(facing);
        duration = SHIELD_DURATION;
        radius = shield.getRadius();
        float arc = shield.getActiveArc();
        float offset = MathUtils.getShortestRotation(shield.getFacing(), facing);
        left = arc >= 360f ? 180f : Math.max(0f, arc * 0.5f - offset);
        right = arc >= 360f ? 180f : Math.max(0f, arc * 0.5f + offset);
    }

    public AoTDGungnirImpactWave(Vector2f point, Vector2f velocity, float facing, boolean exit) {
        super(CombatEngineLayers.UNDER_SHIPS_LAYER);
        shield = null;
        radius = 0f;
        left = right = HULL_SPAN;
        this.exit = exit;
        origin = new Vector2f(point);
        this.velocity = new Vector2f(velocity);
        direction = Misc.getUnitVectorAtDegreeAngle(facing);
        duration = exit ? EXIT_DURATION : ENTRY_DURATION;
    }

    @Override
    public void init(CombatEntityAPI entity) {
        super.init(entity);
        entity.getLocation().set(origin);
    }

    @Override
    public void advance(float amount) {
        if (Global.getCombatEngine().isPaused() || amount <= 0f) return;
        elapsed += amount;
        if (shield != null) {
            Vector2f center = shield.getLocation();
            entity.getLocation().set(center.x + direction.x * radius, center.y + direction.y * radius);
        } else {
            entity.getLocation().set(origin.x + velocity.x * elapsed, origin.y + velocity.y * elapsed);
        }
    }

    @Override
    public boolean isExpired() {
        return elapsed >= duration;
    }

    @Override
    public float getRenderRadius() {
        return shield != null ? MAX_RENDER_RADIUS : HULL_RENDER_RADIUS;
    }

    @Override
    public void render(CombatEngineLayers layer, ViewportAPI viewport) {
        if (isExpired() || viewport.getAlphaMult() <= 0f) return;
        Vector2f point = entity.getLocation();
        FogOfWarAPI fog = Global.getCombatEngine().getFogOfWar(0);
        if (fog != null && !fog.isVisible(point)) return;
        Vector2f center = shield == null ? point : shield.getLocation();
        AoTDGungnirRenderer fx = new AoTDGungnirRenderer(center.x, center.y, direction.x, direction.y);
        float t = elapsed / duration;
        float travel = 1f - (1f - t) * (1f - t);
        float alpha = viewport.getAlphaMult() * (1f - t * t);

        AoTDGungnirRenderer.begin();
        try {
            if (shield != null) {
                float span = Math.min(MAX_SHIELD_SPAN, (float) Math.toDegrees(SHIELD_TRAVEL / radius));
                float front = span * (0.1f + 0.9f * travel);
                float width = Math.min(MAX_SHIELD_WIDTH, radius * SHIELD_WIDTH_MULT);
                renderArc(fx, radius, radius, front, width, alpha, Color.WHITE, ICE);
                float echo = radius + width * (0.2f + travel);
                renderArc(fx, echo, echo, front * ECHO_SPAN_MULT, width * ECHO_WIDTH_MULT, alpha * ECHO_ALPHA_MULT, CORE, VIOLET);
            } else {
                float size = (exit ? EXIT_RADIUS : ENTRY_RADIUS) * (0.15f + 0.85f * travel);
                Color core = exit ? CORE : RIM;
                Color glow = exit ? GOLD : VIOLET;
                renderArc(fx, size, size * 0.75f, HULL_SPAN, size * 0.25f, alpha * (1f - t), core, glow);
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    private void renderArc(AoTDGungnirRenderer fx, float length, float height, float span, float width, float alpha, Color core, Color glow) {
        float start = -Math.min(span, right);
        float end = Math.min(span, left);
        int segments = Math.max(MIN_ARC_SEGMENTS, (int) ((end - start) * 0.5f));
        for (int pass = -1; pass <= 1; pass++) {
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int i = 0; i <= segments; i++) {
                float angle = start + (end - start) * i / segments;
                float f = Math.abs(angle) / span;
                float power = 1f - f * f;
                if (shield != null) {
                    float crest = Math.min(1f, (1f - f) * 5f);
                    power = (0.5f + f * 0.65f) * Math.min(1f, f * 3f) * crest * crest * (3f - 2f * crest);
                }
                double radians = Math.toRadians(angle);
                float x = (float) Math.cos(radians);
                float y = (float) Math.sin(radians);
                if (pass == 0) {
                    float edge = width * power * 0.15f;
                    fx.vertex((length - edge) * x, (height - edge) * y, glow, alpha * power);
                    fx.vertex(length * x, height * y, core, alpha * power);
                } else {
                    fx.vertex(length * x, height * y, glow, alpha * power * 0.75f);
                    fx.vertex((length + pass * width) * x, (height + pass * width) * y, glow, 0f);
                }
            }
            GL11.glEnd();
        }
    }
}
