package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CollisionClass;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.loading.DamagingExplosionSpec;
import org.lazywizard.lazylib.CollisionUtils;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.util.List;

import static data.kaysaar.aotd.vok.weapons.AoTDGungnirRelicPhaseRounds.PEN_EXPLOSIONS;
import static data.kaysaar.aotd.vok.weapons.AoTDGungnirRelicPhaseRounds.PIERCE_DAMAGE_MULTIPLIER;

public class AoTDGungnirRelicPhaseHit extends BaseEveryFrameCombatPlugin {
    private static final float PHASE_DAMAGE_MULT = 3f;
    private static final float MAX_TRACKING_TIME = 12f;
    private static final float COLLISION_RANGE = 9999f;
    private static final int PARTICLE_COUNT = 200;
    private static final Color PARTICLE_COLOR = new Color(102, 17, 193);
    private static final Color EXPLOSION_COLOR = new Color(139, 85, 244);

    private final transient DamagingProjectileAPI proj;
    private final transient ShipAPI target;
    private final transient float hullDamage;
    private final transient float empDamage;
    private final float estimatedHitTime;
    private float elapsed;

    public AoTDGungnirRelicPhaseHit(DamagingProjectileAPI proj, ShipAPI target) {
        this.proj = proj;
        this.target = target;
        hullDamage = proj.getDamageAmount() * PIERCE_DAMAGE_MULTIPLIER * PHASE_DAMAGE_MULT;
        empDamage = proj.getEmpAmount() * PIERCE_DAMAGE_MULTIPLIER;
        float speed = Math.min(proj.getMoveSpeed(), AoTDGungnirRelicProjCorrector.DEFAULT_MAX_SPEED);
        estimatedHitTime = MathUtils.getDistance(proj, target) / speed;
    }

    @Override
    public void advance(float amount, List<InputEventAPI> events) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine.isPaused() || proj == null || target == null) return;

        elapsed += amount;
        if (elapsed >= MAX_TRACKING_TIME) cleanUp();
        if (elapsed < estimatedHitTime) return;
        if (!target.isPhased() && target.getCollisionClass() == CollisionClass.NONE) return;
        if (proj.getSource() != null) {
            float facing = proj.getFacing();
            Vector2f start = proj.getLocation();
            Vector2f end = MathUtils.getPoint(start, COLLISION_RANGE, facing);
            Vector2f entry = CollisionUtils.getCollisionPoint(start, end, target);
            Vector2f exit = CollisionUtils.getCollisionPoint(end, start, target);
            if (entry == null || exit == null) return;

            if (target.isPhased()) {
                AoTDGungnirRiftImpact.spawnPierce(engine, target, entry, exit, facing);
            }
            float distance = MathUtils.getDistance(entry, exit);
            for (int i = 0; i < PEN_EXPLOSIONS; i++) {
                float radius = distance * (i / PEN_EXPLOSIONS);
                Vector2f hit = MathUtils.getPoint(entry, radius, facing);
                engine.spawnDamagingExplosion(createExplosionSpec(), proj.getSource(), hit);
                engine.applyDamage(target, hit, hullDamage, proj.getDamageType(), empDamage, false, false, proj.getSource());
                AoTDGungnirRelicPhaseRounds.spawnPierceArc(engine, proj.getSource(), target, hit, empDamage);
            }
        }
        cleanUp();
    }

    public void cleanUp() {
        Global.getCombatEngine().removePlugin(this);
    }

    public DamagingExplosionSpec createExplosionSpec() {
        return AoTDGungnirRelicPhaseRounds.createExplosionSpec(PARTICLE_COUNT, PARTICLE_COLOR, EXPLOSION_COLOR);
    }
}
