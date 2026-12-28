package com.arsthaumaturgia.boss.giant;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.boss.ModelBoss;
import com.fundamentum.boss.ArenaSpec;
import com.fundamentum.boss.Boss;
import com.fundamentum.boss.BossPhase;
import com.fundamentum.boss.BossSpec;
import com.fundamentum.boss.Bosses;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** This is the Ink Giant, a hooded scribe made of wet ink. It keeps the burned spell book until the fight is over. */
public class InkGiant extends ModelBoss {
    public enum Action { NONE, STAB, SWEEP, WRITE, SPILL, TEAR }

    private static final EntityDataAccessor<Byte> SHOW = SynchedEntityData.defineId(InkGiant.class, EntityDataSerializers.BYTE);
    /** How long the quill is drawn back, or how long it writes. */
    private static final EntityDataAccessor<Integer> WINDUP = SynchedEntityData.defineId(InkGiant.class, EntityDataSerializers.INT);
    /** Where the nib is while it writes. */
    private static final Vector3f WRITING = new Vector3f(-34, 46, -42);

    /** The last spell a player cast and how often in a row. */
    private record Heard(List<AbstractSpellPart> spell, int times) {}

    private final Map<UUID, Heard> heard = new HashMap<>();
    private ItemStack book = ItemStack.EMPTY;
    private BlockPos brazier = BlockPos.ZERO;
    /** Null in a save from before the giant kept it. */
    private ResourceKey<Level> brazierLevel;
    private UUID caller;
    private boolean lost;

    private Action action = Action.NONE;
    private int actionTicks;
    private int afterTicks;
    private int blows;
    private int quillWait = 20;
    private int poolWait = 60;
    private int copyWait = 60;
    private int pageWait;
    private UUID copyTarget;
    private List<AbstractSpellPart> copyOf = List.of();

    public InkGiant(EntityType<? extends InkGiant> type, Level level) {
        super(type, level, GiantPose.SIZE, GiantPose.RISE_TICKS, GiantPose.DEATH_TICKS);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 450).add(Attributes.ATTACK_DAMAGE, 10)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    static BossSpec fight() {
        return BossSpec.builder(ArsThaumaturgia.id("unwritten_hierophant")).name(Component.translatable("entity.ars_thaumaturgia.unwritten_hierophant"))
                .color(BossEvent.BossBarColor.WHITE).visibleInRange(48)
                .arena(ArenaSpec.radius(24, 16).leash().resetWhenEmpty(200))
                .phase(BossPhase.below("pages", 0.5F)).build();
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHOW, (byte) 0);
        builder.define(WINDUP, 1);
    }

    public Action action() {
        return action;
    }

    private void start(Action action) {
        InkGiantRules rules = InkGiantRules.get();
        entityData.set(WINDUP, action == Action.WRITE ? rules.copy().writeTicks() : rules.quill().windup());
        show(action.ordinal());
        this.action = action;
        actionTicks = 0;
        getNavigation().stop();
    }

    // --- how it stands ---

    private void show(int move) {
        entityData.set(SHOW, (byte) move);
        afterTicks = 0;
    }

    @Override
    protected int move() {
        return entityData.get(SHOW);
    }

    @Override
    protected int riseMove() {
        return GiantPose.SPAWN;
    }

    @Override
    protected int deathMove() {
        return GiantPose.DEATH;
    }

    /** The blow starts where the wind-up ends, so there is nothing to fade. */
    @Override
    protected int fade(int from, int to) {
        return to == GiantPose.STABBED || to == GiantPose.SWEPT ? 0 : super.fade(from, to);
    }

    @Override
    protected void fill(float[] o, int move, int ticks) {
        GiantPose.fill(o, move, ticks, entityData.get(WINDUP), Mth.clamp(walkAnimation.speed() * 1.5F, 0, 1));
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(4, 2, 4);
    }

    private Vec3 nib() {
        return position().add(turned(blocks(WRITING), getYRot()));
    }

    /** Its own ink does not slow it. */
    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return !effect.is(MobEffects.MOVEMENT_SLOWDOWN) && super.canBeAffected(effect);
    }

    // --- the burned book ---

    void keep(ItemStack book, BlockPos brazier, UUID caller) {
        this.book = book;
        this.brazier = brazier.immutable();
        this.brazierLevel = level().dimension();
        this.caller = caller;
    }

    /** Lays the book on the brazier it burned in. Only the player who burned it can pick it up. */
    private void giveBack() {
        if (book.isEmpty() || !(level() instanceof ServerLevel here)) return;
        ServerLevel home = brazierLevel == null ? null : here.getServer().getLevel(brazierLevel);
        ServerLevel server = home == null ? here : home;
        // The giant can end up far from its brazier, and nothing can be added to a chunk that is not there.
        server.getChunkAt(brazier);
        ItemEntity item = new ItemEntity(server, brazier.getX() + 0.5, brazier.getY() + 1.1, brazier.getZ() + 0.5, book.copy(), 0, 0, 0);
        item.setUnlimitedLifetime();
        item.setInvulnerable(true);
        if (caller != null) item.setTarget(caller);
        // Another mod can keep items out of the world, and then the book waits for its owner.
        if (!server.addFreshEntity(item) && caller != null) OwedBooks.add(here.getServer(), caller, book);
        book = ItemStack.EMPTY;
    }

    /** Every player left or died, so the giant goes once this tick is over. */
    void playersLost() {
        lost = true;
    }

    /** Covers a kill, a lost fight and a command. An unloaded giant keeps the book in its save. */
    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy()) giveBack();
        super.remove(reason);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!book.isEmpty()) tag.put("Book", book.save(registryAccess()));
        tag.put("Brazier", NbtUtils.writeBlockPos(brazier));
        if (brazierLevel != null) tag.putString("BrazierLevel", brazierLevel.location().toString());
        if (caller != null) tag.putUUID("Caller", caller);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        book = tag.contains("Book") ? ItemStack.parse(registryAccess(), tag.getCompound("Book")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        brazier = NbtUtils.readBlockPos(tag, "Brazier").orElse(BlockPos.ZERO);
        ResourceLocation id = tag.contains("BrazierLevel") ? ResourceLocation.tryParse(tag.getString("BrazierLevel")) : null;
        brazierLevel = id == null ? null : ResourceKey.create(Registries.DIMENSION, id);
        caller = tag.hasUUID("Caller") ? tag.getUUID("Caller") : null;
    }

    // --- the fight ---

    /** A different spell starts the count again and spoils a copy of the old one that is still being written. */
    void hear(ServerPlayer player, List<AbstractSpellPart> spell) {
        Heard last = heard.get(player.getUUID());
        boolean same = last != null && last.spell.equals(spell);
        heard.put(player.getUUID(), new Heard(spell, same ? last.times + 1 : 1));
        if (!same && action() == Action.WRITE && player.getUUID().equals(copyTarget)) {
            ((ServerLevel) level()).sendParticles(InkPool.INK, nib().x, nib().y, nib().z, 20, 0.5, 0.5, 0.5, 0.02);
            stopWriting();
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (lost) {
            discard();
            return;
        }
        InkGiantRules rules = InkGiantRules.get();
        quillWait--;
        poolWait--;
        copyWait--;
        pageWait--;
        if (afterTicks > 0 && --afterTicks == 0) show(GiantPose.NONE);
        if (rising()) return;
        Boss boss = Bosses.get(this);
        if (boss != null && boss.engaged() && boss.phase().equals("pages") && pageWait <= 0 && action != Action.TEAR && action != Action.WRITE) start(Action.TEAR);

        LivingEntity target = getTarget();
        if (action != Action.NONE && action != Action.WRITE && target != null) face(target);
        switch (action) {
            case STAB, SWEEP -> {
                if (++actionTicks >= rules.quill().windup()) strike(rules.quill());
            }
            case SPILL -> {
                if (++actionTicks == GiantPose.SPILL_HIT && target != null) spill(target, rules.pool());
                if (actionTicks >= GiantPose.SPILL_TICKS) start(Action.NONE);
            }
            case TEAR -> {
                if (++actionTicks == GiantPose.TEAR_HIT) tearPages(rules.pages());
                if (actionTicks >= GiantPose.TEAR_TICKS) start(Action.NONE);
            }
            case WRITE -> write(rules.copy());
            case NONE -> choose(rules);
        }
    }

    private void face(LivingEntity target) {
        getLookControl().setLookAt(target, 30, 30);
        turnTo(target.position(), 12);
    }

    private void choose(InkGiantRules rules) {
        if (copyWait <= 0 && findCopy(rules.copy())) return;
        LivingEntity target = getTarget();
        if (target == null) return;
        if (poolWait <= 0 && distanceToSqr(target) < 16 * 16) {
            poolWait = rules.pool().cooldown();
            start(Action.SPILL);
        } else if (distanceTo(target) > rules.quill().reach() - 1) {
            getLookControl().setLookAt(target, 30, 30);
            getNavigation().moveTo(target, 1);
        } else {
            face(target);
            getNavigation().stop();
            if (quillWait <= 0) start(++blows % 3 == 0 ? Action.SWEEP : Action.STAB);
        }
    }

    /** A stab hits the target. A sweep hits every player in front of the giant. */
    private void strike(InkGiantRules.Quill rules) {
        boolean sweep = action == Action.SWEEP;
        LivingEntity target = getTarget();
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        if (sweep) {
            Vec3 ahead = target == null ? getLookAngle() : target.position().subtract(position());
            for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(rules.reach(), 1, rules.reach()))) {
                Vec3 to = player.position().subtract(position());
                if (distanceTo(player) > rules.reach() || to.x * ahead.x + to.z * ahead.z < 0) continue;
                if (player.hurt(damageSources().mobAttack(this), damage * rules.sweep())) player.knockback(0.8, -to.x, -to.z);
            }
        } else if (target != null && distanceTo(target) <= rules.reach()) {
            target.hurt(damageSources().mobAttack(this), damage * rules.stab());
        }
        quillWait = rules.cooldown();
        start(Action.NONE);
        show(sweep ? GiantPose.SWEPT : GiantPose.STABBED);
        afterTicks = GiantPose.AFTER_TICKS;
    }

    private void spill(LivingEntity target, InkGiantRules.Pool rules) {
        InkPool pool = InkGiantContent.POOL.get().create(level());
        if (pool == null) return;
        pool.setPos(target.position());
        pool.setOwner(this);
        pool.setRadius(rules.radius());
        pool.setDuration(rules.duration());
        pool.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, rules.slowTicks(), rules.slowness()));
        level().addFreshEntity(pool);
    }

    private void tearPages(InkGiantRules.Pages rules) {
        for (int i = 0; i < rules.count(); i++) {
            InkGiantPage page = InkGiantContent.PAGE.get().create(level());
            if (page == null) continue;
            page.start(this, Math.PI * 2 * i / rules.count() + random.nextDouble() * 0.5, rules);
            level().addFreshEntity(page);
        }
        if (rules.flux() > 0 && AuraHelper.getFlux(level(), blockPosition()) < rules.fluxLimit()) {
            AuraHelper.addFlux(level(), blockPosition(), rules.flux());
        }
        pageWait = rules.cooldown();
    }

    // --- the spell copy ---

    private boolean findCopy(InkGiantRules.Copy rules) {
        for (var entry : heard.entrySet()) {
            if (entry.getValue().times < rules.casts() || copyTarget(entry.getKey(), rules) == null) continue;
            if (SpellCopy.of(entry.getValue().spell, rules).isEmpty()) continue;
            copyTarget = entry.getKey();
            copyOf = entry.getValue().spell;
            start(Action.WRITE);
            return true;
        }
        return false;
    }

    private ServerPlayer copyTarget(UUID id, InkGiantRules.Copy rules) {
        return level().getPlayerByUUID(id) instanceof ServerPlayer player && player.isAlive() && canAttack(player)
                && distanceTo(player) <= rules.range() && hasLineOfSight(player) ? player : null;
    }

    private void write(InkGiantRules.Copy rules) {
        ServerPlayer player = copyTarget(copyTarget, rules);
        if (player == null) {
            stopWriting();
            return;
        }
        face(player);
        if (actionTicks % 4 == 0) {
            ((ServerLevel) level()).sendParticles(ParticleTypes.ENCHANT, nib().x, nib().y, nib().z, 8, 0.4, 0.4, 0.4, 0.1);
        }
        if (++actionTicks < rules.writeTicks()) return;
        SpellCopy.cast(this, nib(), player, SpellCopy.of(copyOf, rules), rules);
        heard.remove(copyTarget);
        stopWriting();
    }

    private void stopWriting() {
        copyWait = InkGiantRules.get().copy().cooldown();
        copyTarget = null;
        copyOf = List.of();
        start(Action.NONE);
    }
}
