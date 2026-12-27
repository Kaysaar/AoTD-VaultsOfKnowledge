package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.impl.combat.RiftCascadeEffect;
import org.lwjgl.opengl.GL11;

import java.awt.*;

public class AoTDGungnirRenderer {
    public static final Color VOID = new Color(3, 0, 9);
    public static final Color VIOLET = RiftCascadeEffect.STANDARD_RIFT_COLOR;
    public static final Color ICE = new Color(95, 125, 255);
    public static final Color RIM = new Color(210, 178, 255);
    public static final Color GOLD = new Color(255, 162, 34);
    public static final Color GOLD_ARC = new Color(255, 200, 50);
    public static final Color CORE = new Color(255, 244, 180);
    public final float x;
    public final float y;
    protected final float dx;
    protected final float dy;

    public AoTDGungnirRenderer(float x, float y, float dx, float dy) {
        this.x = x;
        this.y = y;
        this.dx = dx;
        this.dy = dy;
    }

    public static void begin() {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
    }

    public void vertex(float along, float across, Color color, float opacity) {
        GL11.glColor4f(color.getRed() / 255f, color.getGreen() / 255f, color.getBlue() / 255f, opacity);
        GL11.glVertex2f(x + dx * along - dy * across, y + dy * along + dx * across);
    }

    public void flare(float along, float across, float radius, float height, Color color, float opacity) {
        for (int i = -1; i <= 1; i += 2) {
            for (int j = -1; j <= 1; j += 2) {
                vertex(along, across, color, opacity);
                vertex(along + i * radius, across, color, 0f);
                vertex(along, across + j * height, color, 0f);
            }
        }
    }
}
