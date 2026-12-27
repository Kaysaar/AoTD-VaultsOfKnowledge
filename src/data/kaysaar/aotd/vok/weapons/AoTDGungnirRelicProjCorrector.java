package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.input.InputEventAPI;

import java.util.List;

public class AoTDGungnirRelicProjCorrector extends BaseEveryFrameCombatPlugin {
    public static final float DEFAULT_MAX_SPEED = 5000f;
    private static final float CORRECTION_DURATION = 5f;
    public static float maxSpeed = DEFAULT_MAX_SPEED;

    private final CombatEntityAPI proj;
    private float elapsed;

    public AoTDGungnirRelicProjCorrector(CombatEntityAPI proj) {
        this.proj = proj;
    }

    @Override
    public void advance(float amount, List<InputEventAPI> events) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine.isPaused() || proj == null) return;
        if (elapsed >= CORRECTION_DURATION) cleanUp();
        elapsed += engine.getElapsedInLastFrame();
        limitSpeed(proj);
    }

    public static void limitSpeed(CombatEntityAPI projectile) {
        float speed = projectile.getVelocity().length();
        if (speed > maxSpeed) {
            projectile.getVelocity().scale(maxSpeed / speed);
        }
    }

    public void cleanUp() {
        Global.getCombatEngine().removePlugin(this);
    }
}
