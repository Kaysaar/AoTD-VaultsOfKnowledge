package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;

import static data.kaysaar.aotd.vok.weapons.AoTDShadowLanceRift.*;

public class AoTDShadowLanceRenderer extends BaseCombatLayeredRenderingPlugin {
    private static final Color MIDTONE = new Color(40, 0, 6);
    private static final Color UMBRA = new Color(5, 0, 2);
    private static final float SPACING = 8f;
    private static final float RENDER_PADDING = 300f;
    private static final float SURGE_SPEED = 2400f;
    private static final float TAPER_LENGTH = 55f;
    private static final float OPENING_LENGTH = 48f;
    private static final float GLOW_TAPER_LENGTH = 35f;
    private static final float MUZZLE_FADE_LENGTH = 18f;
    private static final float SHROUD_WIDTH = 34f;
    private static final float GLOW_WIDTH = 10f;

    private static final int STREAKS_PER_SECTION = 8;
    private static final float STREAK_SECTION_LENGTH = 520f;
    private static final float STREAK_OFFSET = 173f;
    private static final float STREAK_SPEED = 1800f;
    private static final float STREAK_SPEED_STEP = 400f;
    private static final int STREAMER_COUNT = 3;

    private static final float MUZZLE_FLASH_DURATION = 0.12f;
    private static final float IMPACT_FLASH_DURATION = 0.3f;
    private static final float IMPACT_RADIUS = 20f;
    private static final float IMPACT_FLUX_BONUS = 8f;
    private static final float IMPACT_FLASH_BONUS = 9f;
    private static final int IMPACT_SPARK_COUNT = 24;
    private static final float IMPACT_SPARK_RANGE = 90f;
    private static final float IMPACT_SPARK_RANGE_BONUS = 75f;
    private static final float SPARK_LENGTH = 7f;
    private static final float SPARK_WIDTH = 3f;
    private static final float SPARK_TAIL_LENGTH = 12f;
    private static final float SPARK_TAIL_GROWTH = 35f;
    private static final float SPARK_TAIL_WIDTH = 4f;

    private final BeamAPI beam;
    private final float fluxLoad;
    private final float[] center;
    private final float[] width;
    private final float[] surge;
    private final float[] reflection;
    private final float[] opacity;
    private float elapsed;
    private float impactTime = 1f;

    public AoTDShadowLanceRenderer(BeamAPI beam, float fluxLoad) {
        super(CombatEngineLayers.ABOVE_PARTICLES);
        this.beam = beam;
        this.fluxLoad = fluxLoad;
        int count = Math.max(2, 1 + (int) Math.ceil(beam.getWeapon().getRange() / SPACING));
        center = new float[count];
        width = new float[count];
        surge = new float[count];
        reflection = new float[count];
        opacity = new float[count];
    }

    public void impact() {
        impactTime = 0f;
    }

    @Override
    public void advance(float amount) {
        if (Global.getCombatEngine().isPaused() || amount <= 0f) return;
        elapsed += amount;
        impactTime += amount;
        Vector2f from = beam.getFrom();
        Vector2f to = beam.getTo();
        entity.getLocation().set((from.x + to.x) * 0.5f, (from.y + to.y) * 0.5f);
    }

    @Override
    public boolean isExpired() {
        return beam.getWeapon() == null || !beam.getWeapon().getBeams().contains(beam);
    }

    @Override
    public float getRenderRadius() {
        return beam.getLength() * 0.5f + RENDER_PADDING;
    }

    @Override
    public void render(CombatEngineLayers layer, ViewportAPI viewport) {
        float alpha = beam.getBrightness() * viewport.getAlphaMult();
        if (alpha <= 0f) return;
        Vector2f from = beam.getFrom();
        Vector2f to = beam.getTo();
        float length = (float) Math.hypot(to.x - from.x, to.y - from.y);
        if (length < 1f) return;
        AoTDShadowLanceRift fx = new AoTDShadowLanceRift(from.x, from.y, (to.x - from.x) / length, (to.y - from.y) / length);
        FogOfWarAPI fog = Global.getCombatEngine().getFogOfWar(0);
        int steps = Math.min(center.length - 1, (int) Math.ceil(length / SPACING));
        float spacing = Math.max(SPACING, length / steps);
        boolean inView = false;
        for (int i = 0; i <= steps; i++) {
            float x = Math.min(length, i * spacing);
            boolean visible = fog == null || fog.isVisible(from.x + fx.dx * x, from.y + fx.dy * x);
            if (visible) inView = true;
            opacity[i] = visible ? alpha : 0f;
            updateSection(i, x, length);
        }

        if (!inView) return;
        AoTDShadowLanceRift.begin();
        try {
            renderBeam(fx, length, steps, spacing);
            if (opacity[0] > 0f) renderMuzzle(fx, alpha);
            if (opacity[steps] > 0f && beam.getDamageTarget() != null) renderImpact(fx, length, alpha);
        } finally {
            GL11.glPopAttrib();
        }
    }

    private void updateSection(int i, float x, float length) {
        float travel = x - elapsed * SURGE_SPEED;
        reflection[i] = (float) Math.sin(travel / 80f + 0.6f * Math.sin(travel / 35f));
        float front = (float) Math.cos(travel / 90f + 0.5f * Math.sin(travel / 160f));
        float pulse = Math.max(0f, front);
        surge[i] = pulse * pulse * pulse * pulse;
        float rough = (float) Math.sin(i * 2.4f + elapsed * 39f + Math.sin(i * 1.7f));
        float wave = (float) Math.sin(travel / 65f);
        float ripple = (float) Math.sin(x / 22f - elapsed * 26f + wave);
        float taper = Math.min(1f, Math.min(x, length - x) / TAPER_LENGTH);
        float power = 0.8f + 0.4f * fluxLoad;
        float twist = (float) Math.sin(i * 1.8f - elapsed * 42f + ripple);
        center[i] = taper * (wave * 3f + twist * 2f);
        float opening = Math.min(1f, x / OPENING_LENGTH);
        float radius = 3f + 9f * opening * (2f - opening);
        width[i] = power * (radius + taper * (surge[i] * 10f + ripple * 2f + rough * (1f + surge[i] * 3f)));
    }

    private float spread(float x, float length) {
        return Math.min(1f, Math.min(x, length - x) / GLOW_TAPER_LENGTH);
    }

    private void renderBeam(AoTDShadowLanceRift fx, float length, int steps, float spacing) {
        for (int side = -1; side <= 1; side += 2) {
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int i = 0; i <= steps; i++) {
                float x = Math.min(length, i * spacing);
                float y = center[i] + width[i] * side;
                float alpha = opacity[i] * Math.min(1f, x / MUZZLE_FADE_LENGTH);
                fx.vertex(x, center[i], UMBRA, alpha);
                fx.vertex(x, y, MIDTONE, alpha);
            }
            GL11.glEnd();
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int i = 0; i <= steps; i++) {
                float x = Math.min(length, i * spacing);
                float y = center[i] + width[i] * side;
                fx.vertex(x, y, SHROUD, opacity[i]);
                fx.vertex(x, y + side * (SHROUD_WIDTH + width[i]) * spread(x, length), Color.BLACK, 0f);
            }
            GL11.glEnd();
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int i = 0; i <= steps; i++) {
                float x = Math.min(length, i * spacing);
                float y = center[i] + width[i] * side;
                fx.vertex(x, y, OVERLOAD, opacity[i]);
                fx.vertex(x, y + side * (GLOW_WIDTH + width[i] * 0.6f) * spread(x, length), OVERLOAD, 0f);
            }
            GL11.glEnd();
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int i = 0; i <= steps; i++) {
                float x = Math.min(length, i * spacing);
                float y = center[i] + width[i] * side;
                float rim = Math.min(width[i] * 0.8f, 6f + 4f * surge[i]);
                fx.vertex(x, y - side * rim, OVERLOAD, 0f);
                fx.vertex(x, y, LIGHTNING, opacity[i]);
            }
            GL11.glEnd();
            renderReflections(fx, length, steps, spacing, side);
            renderStreamers(fx, length, steps, spacing, side);
        }

        GL11.glBegin(GL11.GL_TRIANGLES);
        int streakCount = STREAKS_PER_SECTION * (int) Math.ceil(length / STREAK_SECTION_LENGTH);
        for (int i = 0; i < streakCount; i++) {
            float speed = STREAK_SPEED + i % 4 * STREAK_SPEED_STEP;
            float sectionStart = i / STREAKS_PER_SECTION * STREAK_SECTION_LENGTH;
            float x = (elapsed * speed + i * STREAK_OFFSET) % STREAK_SECTION_LENGTH + sectionStart;
            if (x >= length) continue;
            int index = Math.min(steps, (int) (x / spacing));
            float offset = (float) Math.sin(i * 5f + elapsed * 5f);
            float y = center[index] + width[index] * offset * 0.6f;
            float tail = Math.max(0f, x - 45f - 35f * surge[index]);
            float light = opacity[index] * Math.min(1f, (length - x) / 35f);
            fx.vertex(x, y, LIGHTNING, light);
            fx.vertex(tail, y + 2f + 3f * offset, OVERLOAD, 0f);
            fx.vertex(tail, y - 2f + 3f * offset, SHROUD, 0f);
        }
        GL11.glEnd();
    }

    private void renderReflections(AoTDShadowLanceRift fx, float length, int steps, float spacing, int side) {
        for (int pass = 0; pass < 2; pass++) {
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int i = 0; i <= steps; i++) {
                float x = Math.min(length, i * spacing);
                float highlight = 0.5f + side * reflection[i] * 0.5f;
                float y = center[i] + side * width[i] * (0.6f + 0.15f * reflection[i]);
                float light = opacity[i] * (0.15f + 0.35f * surge[i] + 0.35f * highlight);
                fx.vertex(x, y, GLOW, light);
                fx.vertex(x, center[i] + side * width[i] * pass, SHROUD, 0f);
            }
            GL11.glEnd();
        }
    }

    private void renderStreamers(AoTDShadowLanceRift fx, float length, int steps, float spacing, int side) {
        for (int strand = 0; strand < STREAMER_COUNT; strand++) {
            float waveScale = 50f + strand * 17f;
            float speed = 22f + strand * 3f;
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int i = 0; i <= steps; i++) {
                float x = Math.min(length, i * spacing);
                float phase = x / waveScale - elapsed * speed + side * (strand + 1);
                float wave = (float) Math.sin(phase);
                float fold = (float) Math.cos(phase * 2f + x / 25f);
                float lift = wave * (8f + 7f * strand + surge[i] * 20f) + fold * 5f;
                float y = center[i] + side * (width[i] + Math.max(-width[i] * 0.6f, lift) * spread(x, length));
                float light = Math.min(1f, Math.max(0f, wave + 0.25f * fold + 0.2f)) * opacity[i];
                fx.vertex(x, y, strand == 0 ? LIGHTNING : OVERLOAD, light);
                fx.vertex(x, y + side * (3f + surge[i] * 6f), OVERLOAD, 0f);
            }
            GL11.glEnd();
        }

        GL11.glBegin(GL11.GL_TRIANGLES);
        for (int i = 1; i < steps; i++) {
            float x = i * spacing;
            float power = opacity[i] * surge[i] * Math.min(1f, x / 60f);
            if (power < 0.1f) continue;
            float y = center[i] + side * width[i];
            float tail = Math.max(x * 0.4f, x - 100f * surge[i]);
            float spread = side * width[i] * (1f + 0.5f * (float) Math.sin(i * 4f + side + elapsed * 32f));
            fx.vertex(x, y, OVERLOAD, power);
            fx.vertex(tail, y + spread, OVERLOAD, 0f);
            fx.vertex(tail, y + spread * 0.4f, SHROUD, 0f);
            if (i % 3 == 0) fx.flare(x, y, 34f, 4f, LIGHTNING, power);
        }
        GL11.glEnd();
    }

    private void renderMuzzle(AoTDShadowLanceRift fx, float alpha) {
        float flash = Math.max(0f, 1f - elapsed / MUZZLE_FLASH_DURATION);
        float flashAlpha = alpha * flash;
        float pulse = 0.6f + 0.4f * surge[0];
        GL11.glBegin(GL11.GL_TRIANGLES);
        fx.flare(-3f, 0f, 20f, 14f, GLOW, alpha * pulse * 0.6f);
        fx.renderLens(0f, 1f, alpha * pulse);
        for (int side = -1; side <= 1; side += 2) {
            float y = side * width[0];
            fx.flare(3f, y, 13f, 5f, LIGHTNING, alpha);
            fx.flare(1f, y, 7f, 2f, Color.WHITE, alpha * (0.5f + 0.5f * flash));
            fx.vertex(1f, y, LIGHTNING, alpha * pulse);
            fx.vertex(3f, 0f, Color.WHITE, alpha * pulse);
            fx.vertex(32f, side * 4f, OVERLOAD, 0f);
            fx.vertex(0f, y, LIGHTNING, flashAlpha);
            fx.vertex(-8f, y + side * 4f, GLOW, flashAlpha);
            fx.vertex(-30f, y + side * 22f, OVERLOAD, 0f);
        }
        fx.flare(0f, 0f, 42f, 9f, Color.WHITE, flashAlpha);
        GL11.glEnd();
    }

    private void renderImpact(AoTDShadowLanceRift fx, float length, float alpha) {
        float flash = Math.max(0f, 1f - impactTime / IMPACT_FLASH_DURATION);
        float radius = IMPACT_RADIUS + IMPACT_FLUX_BONUS * fluxLoad + IMPACT_FLASH_BONUS * flash;
        float sparkRange = IMPACT_SPARK_RANGE + IMPACT_SPARK_RANGE_BONUS * flash;
        GL11.glBegin(GL11.GL_TRIANGLES);
        fx.flare(length, 0f, 35f, 45f + 35f * flash, LIGHTNING, alpha);
        fx.flare(length, 0f, 24f, 15f, Color.WHITE, alpha * (0.4f + 0.6f * flash));
        for (int i = 0; i < IMPACT_SPARK_COUNT; i++) {
            float progress = (elapsed * (3f + i % 4) + i * 0.37f) % 1f;
            float angle = i * 2.4f + 0.7f * (float) Math.sin(i + elapsed * 4f);
            float dx = (float) Math.cos(angle) - 0.6f;
            float dy = (float) Math.sin(angle);
            float distance = radius + progress * sparkRange;
            float x = length + dx * distance;
            float y = dy * distance;
            float tail = distance - SPARK_TAIL_LENGTH - SPARK_TAIL_GROWTH * progress;
            float tailX = length + dx * tail;
            float tailY = dy * tail;
            fx.flare(x, y, SPARK_LENGTH, SPARK_WIDTH, LIGHTNING, alpha * (1f - progress * progress));
            fx.vertex(x, y, LIGHTNING, alpha * (1f - progress));
            fx.vertex(tailX - dy * SPARK_TAIL_WIDTH, tailY + dx * SPARK_TAIL_WIDTH, GLOW, 0f);
            fx.vertex(tailX + dy * SPARK_TAIL_WIDTH, tailY - dx * SPARK_TAIL_WIDTH, SHROUD, 0f);
        }
        GL11.glEnd();
    }
}
