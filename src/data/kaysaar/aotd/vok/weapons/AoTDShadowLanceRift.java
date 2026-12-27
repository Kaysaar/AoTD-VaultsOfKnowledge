package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.impl.combat.RiftLanceEffect;
import com.fs.starfarer.api.impl.combat.dweller.DwellerShroud;
import com.fs.starfarer.api.impl.combat.dweller.RiftLightningEffect;

import java.awt.*;

public class AoTDShadowLanceRift extends AoTDGungnirRenderer {
    public static final Color SHROUD = DwellerShroud.SHROUD_COLOR;
    public static final Color OVERLOAD = DwellerShroud.SHROUD_OVERLOAD_FRINGE_COLOR;
    public static final Color GLOW = DwellerShroud.SHROUD_GLOW_COLOR;
    public static final Color LIGHTNING = RiftLightningEffect.RIFT_LIGHTNING_COLOR;
    public static final Color DARKEN = RiftLanceEffect.getColorForDarkening(SHROUD);

    private static final float FOCUS_START = 0.6f;
    private static final float FOCUS_RANGE = 0.4f;
    private static final float LENS_HALF_HEIGHT = 8f;
    private static final float FLARE_GAP = 6f;
    private static final float FOCUSED_GAP = 1f;

    public AoTDShadowLanceRift(float x, float y, float dx, float dy) {
        super(x, y, dx, dy);
    }

    public void renderLens(float lens, float charge, float alpha) {
        float power = alpha * charge;
        float focus = Math.max(0f, (charge - FOCUS_START) / FOCUS_RANGE);
        float gap = FLARE_GAP - (FLARE_GAP - FOCUSED_GAP) * focus;
        float back = lens - 3f;
        float front = lens + 2f;
        float tip = lens + 3f;
        float flareLength = 4f + 8f * focus;
        for (int side = -1; side <= 1; side += 2) {
            float end = side * LENS_HALF_HEIGHT;
            vertex(back, end, SHROUD, power);
            vertex(lens, end, OVERLOAD, power);
            vertex(front, 0f, GLOW, power);
            vertex(back, end, SHROUD, power);
            vertex(back, 0f, SHROUD, power);
            vertex(front, 0f, GLOW, power);
            vertex(lens, end, OVERLOAD, power);
            vertex(front, 0f, LIGHTNING, power);
            vertex(tip, 0f, LIGHTNING, 0f);
            flare(lens + 2f * focus, side * gap, 4f, 3f, LIGHTNING, power);
        }
        flare(lens, 0f, 3f, 10f, OVERLOAD, power);
        flare(tip, 0f, flareLength, 2f, LIGHTNING, alpha * focus);
        flare(lens, 0f, 7f, 1f, Color.WHITE, alpha * focus * focus);
    }
}
