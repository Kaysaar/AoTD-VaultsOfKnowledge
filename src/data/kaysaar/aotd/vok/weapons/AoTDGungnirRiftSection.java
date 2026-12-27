package data.kaysaar.aotd.vok.weapons;

import java.util.Random;

public class AoTDGungnirRiftSection extends AoTDGungnirRenderer {
    public static final float LIFETIME = 1.4f;
    private static final float FADE_OUT = 0.85f;
    private static final float TAPER_LENGTH = 80f;
    private static final float BASE_WIDTH = 13f;
    private static final float WIDTH_VARIATION = 14f;
    private static final float WAVE_AMPLITUDE = 10f;
    private static final float WAVE_FREQUENCY = 0.02f;
    private static final float WAVE_SPEED = 5f;
    private static final float RIPPLE_AMPLITUDE = 5f;
    private static final float RIPPLE_FREQUENCY = 0.05f;
    private static final float RIPPLE_SPEED = 9f;
    private static final float GLOW_WIDTH = 42f;
    private static final float EDGE_WIDTH = 5f;
    private static final float EDGE_VARIATION = 10f;

    public final float time;
    public final float distance;
    private final float noise;
    private final float tilt;
    private float brightness;
    private float width;
    private float center;

    public AoTDGungnirRiftSection(float x, float y, float dx, float dy, float time, float distance, Random random) {
        super(x, y, dx, dy);
        this.time = time;
        this.distance = distance;
        noise = random.nextFloat();
        tilt = random.nextFloat() * 2f - 1f;
    }

    public void update(float age, float start, float behind, float alpha) {
        float taper = Math.max(0f, Math.min(1f, (distance - start) / TAPER_LENGTH));
        float spread = Math.max(0f, Math.min(2f, behind / AoTDGungnirSpear.LENGTH));
        float roughness = Math.max(0f, spread - 1f);
        float fade = Math.max(0f, Math.min(1f, (LIFETIME - age) / FADE_OUT));
        float wave = (float) Math.sin(distance * WAVE_FREQUENCY - age * WAVE_SPEED);
        float ripple = (float) Math.sin(distance * RIPPLE_FREQUENCY + age * RIPPLE_SPEED);
        float variation = WIDTH_VARIATION * noise + WAVE_AMPLITUDE * wave + RIPPLE_AMPLITUDE * ripple;
        float drift = 0.2f * tilt + 0.2f * (float) Math.sin(distance * 0.03f);
        width = taper * fade * (BASE_WIDTH * spread + roughness * variation);
        center = width * roughness * drift;
        brightness = alpha * taper * Math.min(1f, spread * 0.75f) * Math.min(1f, fade * 3f);
    }

    public void renderVoid() {
        vertex(0f, center - width, VOID, brightness);
        vertex(0f, center + width, VOID, brightness);
    }

    public void renderGlow(int side) {
        float edge = center + side * width;
        float glow = Math.min(width * 2f, GLOW_WIDTH + width * 0.8f);
        vertex(0f, edge, side > 0 ? VIOLET : ICE, brightness * (0.5f + noise * 0.5f));
        vertex(0f, side * glow, VIOLET, 0f);
    }

    public void renderEdge(int side) {
        float edge = center + side * width;
        float thickness = Math.min(width * 0.4f, EDGE_WIDTH + noise * EDGE_VARIATION);
        vertex(0f, edge - side * thickness, VIOLET, 0f);
        vertex(0f, edge, RIM, brightness);
    }
}
