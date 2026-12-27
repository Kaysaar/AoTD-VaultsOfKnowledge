package data.kaysaar.aotd.vok.weapons;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseCombatLayeredRenderingPlugin;
import com.fs.starfarer.api.combat.BoundsAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.combat.threat.RoilingSwarmEffect;
import com.fs.starfarer.api.impl.combat.threat.RoilingSwarmEffect.RoilingSwarmParams;
import com.fs.starfarer.api.impl.combat.threat.RoilingSwarmEffect.SwarmMember;
import com.fs.starfarer.api.util.Misc;
import org.lwjgl.util.vector.Vector2f;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AoTDFleijaCorrosion extends BaseCombatLayeredRenderingPlugin {
    private static final float DURATION = 20f;
    private static final float TICK_INTERVAL = 0.5f;
    private static final float FINISHING_DAMAGE = 100f;
    private static final int FRAGMENTS_PER_ROCKET = 8;
    private static final int MIN_SWARM_LIMIT = 160;
    private static final int MAX_SWARM_LIMIT = 420;
    private static final float FRAGMENTS_PER_RADIUS = 3f;
    private static final float REPLICATION_DELAY = 1f;
    private static final float REPLICATION_DURATION = 18f;
    private static final float REPLICATION_FADE_IN = 0.2f;
    private static final float FRAGMENT_SIZE = 4f;
    private static final float FRAGMENT_DRIFT = 2f;
    private static final float CRAWL_RATE = 4f;
    private static final float MIN_DESPAWN_TIME = 0.3f;
    private static final float MAX_DESPAWN_TIME = 0.7f;
    private static final float FLASH_RATE = 8f;
    private static final float FLASH_RADIUS = 6f;
    private static final Color FLASH_FRINGE = new Color(140, 140, 140, 100);
    private static final Color FLASH_CORE = new Color(215, 215, 215, 180);

    private final ShipAPI source;
    private final ShipAPI target;
    private final int owner;
    private final float initialHull;
    private final int swarmLimit;
    private final List<Vector2f> pendingImpacts = new ArrayList<>();
    private final List<Vector2f> hullPoints = new ArrayList<>();
    private final Path2D.Float hullOutline = new Path2D.Float();
    private int delivered;
    private float elapsed;
    private float nextTick = TICK_INTERVAL;
    private RoilingSwarmEffect swarm;
    private boolean expired;

    public AoTDFleijaCorrosion(ShipAPI source, ShipAPI target, int owner) {
        this.source = source;
        this.target = target;
        this.owner = owner;
        initialHull = target.getHitpoints();
        int capacity = Math.round(target.getCollisionRadius() * FRAGMENTS_PER_RADIUS);
        swarmLimit = Math.max(MIN_SWARM_LIMIT, Math.min(MAX_SWARM_LIMIT, capacity));
    }

    @Override
    public void advance(float amount) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (expired || entity == null || engine.isPaused() || amount <= 0f) return;
        if (!AoTDFleijaEffect.isValidTarget(engine, owner, target)) {
            expired = true;
            return;
        }
        trackHull();
        if (!pendingImpacts.isEmpty()) {
            if (swarm == null) createSwarm();
            for (Vector2f offset : pendingImpacts) {
                Vector2f point = Misc.rotateAroundOrigin(offset, target.getFacing());
                Vector2f.add(point, target.getLocation(), point);
                releaseNanites(point);
            }
            pendingImpacts.clear();
        }
        elapsed += amount;
        replicate();
        if (swarm != null) moveNanites();
        ShipAPI player = engine.getPlayerShip();
        if (player == target || (player == source && source.getShipTarget() == target)) {
            int remaining = (int) Math.ceil(Math.max(0f, DURATION - elapsed));
            engine.maintainStatusForPlayerShip(this, AoTDFleijaEffect.LAUNCHER_ICON, "FLEIJA corrosion",
                    remaining + "s until hull failure", player == target);
        }
        while (elapsed >= nextTick) {
            float damage = initialHull * TICK_INTERVAL / DURATION;
            float limit = initialHull * (1f - nextTick / DURATION);
            float hull = target.getHitpoints();
            float remaining = Math.max(0f, Math.min(hull - damage, limit));
            target.setHitpoints(remaining);
            if (Misc.shouldShowDamageFloaty(source, target)) {
                engine.addFloatingDamageText(target.getLocation(), hull - remaining, 0f, Misc.FLOATY_HULL_DAMAGE_COLOR, target, source);
            }
            if (remaining <= 0f) {
                if (!target.isHulk()) {
                    engine.applyDamage(target, target.getLocation(), FINISHING_DAMAGE, DamageType.ENERGY, 0f, true, false, source, false);
                }
                expired = true;
                return;
            }
            nextTick += TICK_INTERVAL;
        }
    }

    private void trackHull() {
        entity.getLocation().set(target.getLocation());
        entity.getVelocity().set(target.getVelocity());
        entity.setFacing(target.getFacing());
    }

    public void queueImpact(Vector2f point) {
        Vector2f offset = Vector2f.sub(point, target.getLocation(), null);
        pendingImpacts.add(Misc.rotateAroundOrigin(offset, -target.getFacing()));
    }

    private void releaseNanites(Vector2f point) {
        for (int i = 0; i < FRAGMENTS_PER_ROCKET; i++) {
            if (swarm.getMembers().size() >= swarmLimit) return;
            SwarmMember fragment = swarm.addMember();
            fragment.loc.set(point);
            delivered++;
        }
    }

    private void replicate() {
        if (delivered == 0 || elapsed <= REPLICATION_DELAY || elapsed >= DURATION) return;
        List<SwarmMember> members = swarm.getMembers();
        int parents = members.size();
        if (parents == 0 || parents >= swarmLimit || swarm.isDespawning()) return;
        float progress = Math.min(1f, (elapsed - REPLICATION_DELAY) / REPLICATION_DURATION);
        float growth = (float) Math.pow((float) swarmLimit / delivered, progress);
        int population = Math.min(swarmLimit, Math.round(delivered * growth));
        for (int i = parents; i < population; i++) {
            SwarmMember parent = members.get(Misc.random.nextInt(parents));
            SwarmMember child = swarm.addMember();
            child.loc.set(parent.loc);
            child.fader.setDurationIn(REPLICATION_FADE_IN);
            parent.flash();
            child.flash();
        }
    }

    private void createSwarm() {
        BoundsAPI bounds = target.getExactBounds();
        List<BoundsAPI.SegmentAPI> edges = bounds == null ? null : bounds.getOrigSegments();
        if (edges != null && !edges.isEmpty()) {
            Vector2f start = edges.get(0).getP1();
            hullOutline.moveTo(start.x, start.y);
            for (BoundsAPI.SegmentAPI edge : edges) {
                Vector2f end = edge.getP2();
                hullOutline.lineTo(end.x, end.y);
            }
            hullOutline.closePath();
        }
        RoilingSwarmParams params = new RoilingSwarmParams();
        params.withInitialMembers = false;
        params.withRespawn = false;
        params.baseSpriteSize = FRAGMENT_SIZE;
        params.baseScale = 1f;
        params.scaleRange = 0f;
        params.maxOffset = target.getCollisionRadius();
        if (!hullOutline.getBounds2D().isEmpty()) params.offsetModifier = this::pickHullPoint;
        params.swarmLeadsByFractionOfVelocity = 0f;
        params.baseSpringFreeLength = FRAGMENT_DRIFT;
        params.springFreeLengthRange = 0f;
        params.minDespawnTime = MIN_DESPAWN_TIME;
        params.maxDespawnTime = MAX_DESPAWN_TIME;
        params.flashFringeColor = FLASH_FRINGE;
        params.flashCoreColor = FLASH_CORE;
        params.flashCoreRadiusMult = 0f;
        params.flashFrequency = FLASH_RATE;
        params.flashProbability = 1f;
        params.flashRadius = FLASH_RADIUS;
        params.renderFlashOnSameLayer = true;
        swarm = new RoilingSwarmEffect(entity, params);
    }

    private void pickHullPoint(SwarmMember fragment) {
        if (hullPoints.isEmpty()) {
            Rectangle2D area = hullOutline.getBounds2D();
            int cells = (int) Math.ceil(Math.sqrt(swarmLimit));
            float width = (float) area.getWidth() / cells;
            float height = (float) area.getHeight() / cells;
            for (int column = 0; column < cells; column++) {
                for (int row = 0; row < cells; row++) {
                    float x = (float) area.getMinX() + (column + Misc.random.nextFloat()) * width;
                    float y = (float) area.getMinY() + (row + Misc.random.nextFloat()) * height;
                    if (hullOutline.contains(x, y)) hullPoints.add(new Vector2f(x, y));
                }
            }
            Collections.shuffle(hullPoints, Misc.random);
        }
        if (!hullPoints.isEmpty()) fragment.offset = hullPoints.remove(hullPoints.size() - 1);
    }

    private void moveNanites() {
        Vector2f center = target.getLocation();
        Vector2f forward = Misc.getUnitVectorAtDegreeAngle(target.getFacing());
        for (SwarmMember fragment : swarm.getMembers()) {
            Vector2f offset = fragment.offset;
            double phase = elapsed * CRAWL_RATE + Math.toRadians(fragment.angle);
            float x = center.x + offset.x * forward.x - offset.y * forward.y + FRAGMENT_DRIFT * (float) Math.cos(phase);
            float y = center.y + offset.x * forward.y + offset.y * forward.x + FRAGMENT_DRIFT * (float) Math.sin(phase);
            float spread = fragment.fader.getBrightness();
            fragment.loc.x += (x - fragment.loc.x) * spread;
            fragment.loc.y += (y - fragment.loc.y) * spread;
            fragment.vel.set(0f, 0f);
        }
    }

    @Override
    public boolean isExpired() {
        return expired;
    }

    @Override
    public void cleanup() {
        if (swarm != null) swarm.setForceDespawn(true);
        target.removeCustomData(AoTDFleijaEffect.CARRIER_ID);
    }
}
