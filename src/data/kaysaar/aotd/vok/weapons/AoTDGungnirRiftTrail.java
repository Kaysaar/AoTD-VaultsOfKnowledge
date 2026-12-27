package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.impl.combat.NegativeExplosionVisual;
import com.fs.starfarer.api.impl.combat.RiftCascadeEffect;
import com.fs.starfarer.api.impl.combat.RiftCascadeMineExplosion;
import com.fs.starfarer.api.impl.combat.RiftLanceEffect;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.ArrayList;
import java.util.Random;

public class AoTDGungnirRiftTrail extends BaseCombatLayeredRenderingPlugin {
    private static final String TRAIL_KEY = "aotd_gungnir_rift";
    private static final float SPACING = 12f;
    private static final float MIN_TRAIL_START = 180f;
    private static final float HULL_CLEARANCE = 60f;
    private static final float RENDER_PADDING = 250f;

    private static final float IMPACT_VIEW_RADIUS = 300f;
    private static final float SHIELD_RIFT_RADIUS = 38f;
    private static final float HULL_RIFT_RADIUS = 55f;
    private static final float IMPACT_FADE_IN = 0.06f;
    private static final float IMPACT_FADE_OUT = 0.85f;
    private static final float IMPACT_THICKNESS = 36f;
    private static final float DARKENING_SIZE_MULT = 1.5f;
    private static final float DARKENING_DURATION = 1f;
    private static final RiftLanceEffect RIFT_LANCE = new RiftLanceEffect();

    private final ArrayList<AoTDGungnirRiftSection> sections = new ArrayList<>();
    private final Random random = new Random();
    private final ShipAPI source;
    private DamagingProjectileAPI projectile;
    private AoTDGungnirSpear spear;
    private float elapsed;
    private float length;
    private float trailStart = MIN_TRAIL_START;
    private float renderRadius = RENDER_PADDING;

    public AoTDGungnirRiftTrail(DamagingProjectileAPI projectile) {
        super(CombatEngineLayers.BELOW_SHIPS_LAYER);
        source = projectile.getSource();
        Vector2f start = projectile.getLocation();
        double angle = Math.toRadians(projectile.getFacing());
        sections.add(new AoTDGungnirRiftSection(start.x, start.y, (float) Math.cos(angle), (float) Math.sin(angle), 0f, 0f, random));
    }

    public static void start(CombatEngineAPI engine, DamagingProjectileAPI projectile) {
        if (projectile.getCustomData().containsKey(TRAIL_KEY)) return;
        AoTDGungnirRiftTrail trail = new AoTDGungnirRiftTrail(projectile);
        trail.attach(engine, projectile);
        engine.addLayeredRenderingPlugin(trail).getLocation().set(projectile.getLocation());
    }

    private void attach(CombatEngineAPI engine, DamagingProjectileAPI projectile) {
        this.projectile = projectile;
        if (projectile.getCustomData().get(TRAIL_KEY) instanceof AoTDGungnirRiftTrail duplicate && duplicate != this) {
            duplicate.sections.clear();
            duplicate.projectile = null;
            spear = duplicate.spear;
        } else {
            spear = new AoTDGungnirSpear(projectile);
            engine.addLayeredRenderingPlugin(spear);
        }
        projectile.setCustomData(TRAIL_KEY, this);
    }

    public static void impact(CombatEngineAPI engine, DamagingProjectileAPI projectile, Vector2f point, boolean shieldHit) {
        if (projectile.getCustomData().get(TRAIL_KEY) instanceof AoTDGungnirRiftTrail trail && trail.projectile == projectile) {
            trail.extend(point);
        }
        FogOfWarAPI fog = engine.getFogOfWar(0);
        if (fog != null && !fog.isVisible(point)) return;
        if (!engine.getViewport().isNearViewport(point, IMPACT_VIEW_RADIUS)) return;
        float radius = shieldHit ? SHIELD_RIFT_RADIUS : HULL_RIFT_RADIUS;
        Color color = RiftCascadeEffect.STANDARD_RIFT_COLOR;
        NegativeExplosionVisual.NEParams params = RiftCascadeMineExplosion.createStandardRiftParams(color, radius);
        params.withHitGlow = false;
        params.blackColor = AoTDGungnirRenderer.VOID;
        params.fadeIn = IMPACT_FADE_IN;
        params.fadeOut = IMPACT_FADE_OUT;
        params.thickness = IMPACT_THICKNESS;
        NegativeExplosionVisual impact = shieldHit ? new NegativeExplosionVisual(params) : new AoTDGungnirRiftImpact(params);
        engine.addLayeredRenderingPlugin(impact).getLocation().set(point);
        if (shieldHit) {
            Color darkening = RiftLanceEffect.getColorForDarkening(color);
            float size = radius * DARKENING_SIZE_MULT;
            RIFT_LANCE.spawnHitDarkening(darkening, params.underglow, point, new Vector2f(), size, DARKENING_DURATION);
        }
    }

    public static void pierce(CombatEngineAPI engine, DamagingProjectileAPI previous, CombatEntityAPI next) {
        if (!(next instanceof DamagingProjectileAPI successor)) return;
        if (previous.getCustomData().get(TRAIL_KEY) instanceof AoTDGungnirRiftTrail trail && !trail.isExpired()) {
            previous.removeCustomData(TRAIL_KEY);
            trail.spear.finish();
            trail.attach(engine, successor);
            trail.extend(successor.getLocation());
        } else {
            start(engine, successor);
        }
    }

    private void extend(Vector2f point) {
        if (sections.isEmpty()) return;
        AoTDGungnirRiftSection last = sections.get(sections.size() - 1);
        float dx = point.x - last.x;
        float dy = point.y - last.y;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        if (distance < SPACING) return;
        dx /= distance;
        dy /= distance;
        for (float offset = SPACING; offset <= distance; offset += SPACING) {
            float time = last.time + (elapsed - last.time) * offset / distance;
            length += SPACING;
            float x = last.x + dx * offset;
            float y = last.y + dy * offset;
            sections.add(new AoTDGungnirRiftSection(x, y, dx, dy, time, length, random));
        }
    }

    @Override
    public void advance(float amount) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine.isPaused() || amount <= 0f || isExpired()) return;
        elapsed += amount;
        if (projectile != null) {
            if (!engine.isEntityInPlay(projectile) || projectile.didDamage()) {
                projectile = null;
            } else {
                extend(projectile.getLocation());
            }
        }
        int expired = 0;
        int limit = projectile == null ? sections.size() : sections.size() - 1;
        while (expired < limit && elapsed - sections.get(expired).time >= AoTDGungnirRiftSection.LIFETIME) {
            expired++;
        }
        if (expired > 0) sections.subList(0, expired).clear();
        if (sections.isEmpty()) return;
        AoTDGungnirRiftSection first = sections.get(0);
        AoTDGungnirRiftSection last = sections.get(sections.size() - 1);
        if (source != null && engine.isEntityInPlay(source)) {
            Vector2f center = source.getLocation();
            float along = (center.x - first.x) * first.dx + (center.y - first.y) * first.dy;
            trailStart = Math.max(trailStart, first.distance + along + source.getCollisionRadius() + HULL_CLEARANCE);
        }
        entity.getLocation().set((first.x + last.x) * 0.5f, (first.y + last.y) * 0.5f);
        renderRadius = sections.size() * SPACING * 0.5f + RENDER_PADDING;
    }

    @Override
    public boolean isExpired() {
        return sections.isEmpty();
    }

    @Override
    public float getRenderRadius() {
        return renderRadius;
    }

    private void updateSections(int first, int limit, float start, float end, float alpha) {
        for (int i = first; i < limit; i++) {
            AoTDGungnirRiftSection section = sections.get(i);
            section.update(elapsed - section.time, start, end - section.distance, alpha);
        }
    }

    @Override
    public void render(CombatEngineLayers layer, ViewportAPI viewport) {
        if (length <= trailStart || sections.size() < 2 || viewport.getAlphaMult() <= 0f) return;
        FogOfWarAPI fog = spear.getFlightFog();
        float alpha = viewport.getAlphaMult();
        float start = trailStart;
        int first = 0;
        if (fog != null) {
            for (int i = 0; i < sections.size(); i++) {
                AoTDGungnirRiftSection section = sections.get(i);
                if (fog.isVisible(section.x, section.y)) continue;
                updateSections(first, i + 1, start, section.distance - SPACING, alpha);
                first = i + 1;
                start = Math.max(trailStart, section.distance + SPACING);
            }
        }
        float trailEnd = length;
        Vector2f tip = projectile == null ? null : projectile.getLocation();
        if (tip != null && fog != null && !fog.isVisible(tip)) tip = null;
        if (tip != null) {
            AoTDGungnirRiftSection last = sections.get(sections.size() - 1);
            trailEnd += (tip.x - last.x) * last.dx + (tip.y - last.y) * last.dy;
        }
        updateSections(first, sections.size(), start, trailEnd, alpha);

        AoTDGungnirRenderer.begin();
        try {
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (AoTDGungnirRiftSection section : sections) {
                section.renderVoid();
            }
            endStrip(tip);

            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            for (int side = -1; side <= 1; side += 2) {
                GL11.glBegin(GL11.GL_QUAD_STRIP);
                for (AoTDGungnirRiftSection section : sections) {
                    section.renderGlow(side);
                }
                endStrip(tip);
                GL11.glBegin(GL11.GL_QUAD_STRIP);
                for (AoTDGungnirRiftSection section : sections) {
                    section.renderEdge(side);
                }
                endStrip(tip);
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    private void endStrip(Vector2f tip) {
        if (tip != null) {
            GL11.glColor4f(0f, 0f, 0f, 0f);
            GL11.glVertex2f(tip.x, tip.y);
            GL11.glVertex2f(tip.x, tip.y);
        }
        GL11.glEnd();
    }
}
