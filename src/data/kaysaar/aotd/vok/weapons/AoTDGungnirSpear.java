package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.combat.EmpArcEntityAPI.EmpArcParams;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;

public class AoTDGungnirSpear extends BaseCombatLayeredRenderingPlugin {
    public static final float LENGTH = 64f;
    private static final float WIDTH = 20f;
    private static final float GLOW_WIDTH = 42f;
    private static final float GLOW_LENGTH = 104f;
    private static final float GLOW_ALPHA = 0.3f;
    private static final Color GLOW_COLOR = new Color(255, 205, 75);

    private static final float MIN_ARC_INTERVAL = 0.05f;
    private static final float MAX_ARC_INTERVAL = 0.07f;
    private static final float ARC_DURATION = 0.08f;
    private static final float ARC_WIDTH = 2.5f;
    private static final float ARC_CORE_WIDTH = 1f;
    private static final float MIN_TIP_OFFSET = 6f;
    private static final float MAX_TIP_OFFSET = 16f;
    private static final float MIN_TAIL_OFFSET = 4f;
    private static final float MAX_TAIL_OFFSET = 14f;

    private final DamagingProjectileAPI projectile;
    private final boolean friendly;
    private final SpriteAPI spear;
    private final SpriteAPI glow;
    private float nextArc;
    private float arcSide = 1f;
    private boolean finished;

    public AoTDGungnirSpear(DamagingProjectileAPI projectile) {
        super(CombatEngineLayers.ABOVE_SHIPS_AND_MISSILES_LAYER);
        this.projectile = projectile;
        friendly = projectile.getOwner() == 0;
        spear = Global.getSettings().getSprite("fx", "aotd_gungnir_spear");
        spear.setSize(WIDTH, LENGTH);
        spear.setNormalBlend();
        glow = Global.getSettings().getSprite("graphics/fx/hit_glow.png");
        glow.setSize(GLOW_WIDTH, GLOW_LENGTH);
        glow.setColor(GLOW_COLOR);
        glow.setAdditiveBlend();
    }

    @Override
    public void init(CombatEntityAPI entity) {
        super.init(entity);
        entity.getLocation().set(projectile.getLocation());
    }

    @Override
    public void advance(float amount) {
        Vector2f tip = projectile.getLocation();
        entity.getLocation().set(tip);
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine.isPaused() || amount <= 0f || isExpired()) return;
        nextArc -= amount;
        if (nextArc > 0f) return;
        if (!engine.getViewport().isNearViewport(tip, LENGTH)) return;
        FogOfWarAPI fog = getFlightFog();
        if (fog != null && !fog.isVisible(tip)) return;
        Vector2f dir = Misc.getUnitVectorAtDegreeAngle(projectile.getFacing());
        float tail = LENGTH - MathUtils.getRandomNumberInRange(MIN_TAIL_OFFSET, MAX_TAIL_OFFSET);
        float blade = MathUtils.getRandomNumberInRange(MIN_TIP_OFFSET, MAX_TIP_OFFSET);
        float bladeOffset = arcSide * 2f;
        Vector2f from = new Vector2f(tip.x - dir.x * blade + dir.y * bladeOffset, tip.y - dir.y * blade - dir.x * bladeOffset);
        Vector2f to = new Vector2f(tip.x - dir.x * tail - dir.y * arcSide, tip.y - dir.y * tail + dir.x * arcSide);
        if (fog != null && (!fog.isVisible(from) || !fog.isVisible(to))) return;
        spawnArc(engine, from, to);
        arcSide = -arcSide;
        nextArc = MathUtils.getRandomNumberInRange(MIN_ARC_INTERVAL, MAX_ARC_INTERVAL);
    }

    private void spawnArc(CombatEngineAPI engine, Vector2f from, Vector2f to) {
        EmpArcParams params = new EmpArcParams();
        params.segmentLengthMult = 0.4f;
        params.zigZagReductionFactor = 0.2f;
        params.movementDurOverride = ARC_DURATION;
        params.nonBrightSpotMinBrightness = 0.25f;
        params.flamesOutMissiles = false;
        EmpArcEntityAPI arc = engine.spawnEmpArcVisual(from, projectile, to, projectile,
                ARC_WIDTH, AoTDGungnirRenderer.GOLD, Color.white, params);
        arc.setLayer(arcSide > 0f ? CombatEngineLayers.ABOVE_PARTICLES_LOWER : CombatEngineLayers.ABOVE_SHIPS_LAYER);
        arc.setUpdateFromOffsetEveryFrame(true);
        arc.setSingleFlickerMode(true);
        arc.setCoreWidthOverride(ARC_CORE_WIDTH);
        arc.setRenderGlowAtStart(false);
        arc.setRenderGlowAtEnd(false);
    }

    public void finish() {
        finished = true;
    }

    public FogOfWarAPI getFlightFog() {
        return friendly ? null : Global.getCombatEngine().getFogOfWar(0);
    }

    @Override
    public boolean isExpired() {
        return finished || projectile.didDamage() || !Global.getCombatEngine().isEntityInPlay(projectile);
    }

    @Override
    public void render(CombatEngineLayers layer, ViewportAPI viewport) {
        if (isExpired()) return;
        Vector2f tip = projectile.getLocation();
        FogOfWarAPI fog = getFlightFog();
        if (fog != null && !fog.isVisible(tip)) return;
        float alpha = viewport.getAlphaMult();
        if (alpha <= 0f) return;
        float facing = projectile.getFacing();
        Vector2f dir = Misc.getUnitVectorAtDegreeAngle(facing);
        float x = tip.x - dir.x * LENGTH * 0.5f;
        float y = tip.y - dir.y * LENGTH * 0.5f;
        glow.setAngle(facing - 90f);
        glow.setAlphaMult(alpha * GLOW_ALPHA);
        glow.renderAtCenter(x, y);
        spear.setAngle(facing - 90f);
        spear.setAlphaMult(alpha);
        spear.renderAtCenter(x, y);
    }
}
