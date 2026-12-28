package com.arsthaumaturgia;

import com.arsthaumaturgia.boss.giant.InkGiant;
import com.arsthaumaturgia.boss.giant.InkGiantContent;
import com.arsthaumaturgia.boss.giant.InkGiantPage;
import com.arsthaumaturgia.boss.giant.InkGiantRules;
import com.arsthaumaturgia.boss.giant.OwedBooks;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.spell.SpellCaster;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectSnare;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import com.hollingsworth.arsnouveau.setup.registry.DataComponentRegistry;
import com.hollingsworth.arsnouveau.setup.registry.ModPotions;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

final class InkGiantSelfTest extends StageSelfTest {
    private static final AbstractSpellPart[] HARM = {MethodProjectile.INSTANCE, EffectHarm.INSTANCE};
    private static final AbstractSpellPart[] SNARE = {MethodProjectile.INSTANCE, EffectSnare.INSTANCE};

    private InkGiantSelfTest(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        super(level, failures, "ink giant");
    }

    static void run(ServerLevel level, List<String> failures) throws ReflectiveOperationException {
        PiecesSelfTest.spawn(level, failures, "unwritten_hierophant");
        Difficulty before = level.getDifficulty();
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        try {
            new InkGiantSelfTest(level, failures).play();
        } finally {
            level.getServer().setDifficulty(before, true);
        }
    }

    @Override
    void scenes() {
        scene("no room", this::noRoom);
        scene("call to loot", this::callToLoot);
        scene("repeat call", this::repeatCall);
        scene("lost fight", this::lostFight);
        scene("save and load", this::saveAndLoad);
        scene("book that is refused", this::refusedBook);
        scene("quill and ink", this::quillAndInk);
        scene("spell copy", this::spellCopy);
        scene("changed spell", this::changedSpell);
        scene("pages and Flux", this::pages);
    }

    private static ItemStack spellBook() {
        var book = new ItemStack(item("ars_nouveau:archmage_spell_book"));
        book.set(DataComponentRegistry.SPELL_CASTER.get(), new SpellCaster().setSpell(new Spell(HARM)));
        return book;
    }

    private static boolean isBook(ItemStack stack) {
        return ItemStack.matches(stack, spellBook());
    }

    private BlockPos brazier() {
        return base.north(3);
    }

    private void putBrazier() {
        put(brazier(), BlockRegistry.RITUAL_BLOCK.get().defaultBlockState());
    }

    private void burn(ServerPlayer player) {
        player.setShiftKeyDown(true);
        useOn(player, brazier(), spellBook());
        player.setShiftKeyDown(false);
    }

    private List<InkGiant> giants() {
        return level.getEntitiesOfClass(InkGiant.class, new AABB(base).inflate(40), InkGiant::isAlive);
    }

    private InkGiant called(ServerPlayer player) {
        putBrazier();
        burn(player);
        if (giants().size() != 1) throw new IllegalStateException("the book called " + giants().size() + " giants");
        return giants().getFirst();
    }

    /** A giant that can't walk, so that only what the scene is about reaches the player. */
    private InkGiant rooted(int away) {
        InkGiant giant = mob(InkGiantContent.INK_GIANT.get(), base.north(away), false);
        giant.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        return giant;
    }

    private ServerPlayer tough(String name) {
        ServerPlayer player = login(name);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        player.setHealth(400);
        return player;
    }

    private void noRoom() {
        ServerPlayer player = login("giant_room");
        putBrazier();
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-HALF, 3, -HALF), base.offset(HALF, 3, HALF))) put(pos, Blocks.STONE.defaultBlockState());
        burn(player);
        check(giants().isEmpty(), "a giant rose under a low roof");
        check(isBook(player.getMainHandItem()), "the book was taken without a fight");
    }

    private void callToLoot() {
        ServerPlayer player = tough("giant_call");
        putBrazier();
        useOn(player, brazier(), spellBook());
        check(giants().isEmpty(), "the book burned without sneaking");
        InkGiant giant = called(player);
        check(player.getMainHandItem().isEmpty(), "the book was not taken");
        burn(player);
        check(giants().size() == 1 && isBook(player.getMainHandItem()), "a second giant could be called");
        player.getInventory().clearContent();
        advance(20);
        check(lying(InkGiantSelfTest::isBook) == 0, "the book came back before the fight was over");

        giant.hurt(level.damageSources().playerAttack(player), 100000);
        check(until(100, giant::isRemoved), "the giant did not die");
        advance(2);
        var weapons = TagKey.create(Registries.ITEM, ArsThaumaturgia.id("boss_drops/unwritten_hierophant"));
        // The player may have picked some of it up already.
        int pages = lying(s -> s.is(InkGiantContent.BLANK_PAGE.get())) + held(player, s -> s.is(InkGiantContent.BLANK_PAGE.get()));
        int arms = lying(s -> s.is(weapons)) + held(player, s -> s.is(weapons));
        check(pages == 1, "dropped " + pages + " Blank Pages");
        check(arms == 1, "dropped " + arms + " weapons");
        check(lying(InkGiantSelfTest::isBook) + held(player, InkGiantSelfTest::isBook) == 1, "the book did not come back with its spell");
        stand(player, brazier().above());
        check(until(60, () -> held(player, InkGiantSelfTest::isBook) == 1), "the caller could not pick the book up");
    }

    /** After a win the next call needs 5,000 Source in jars nearby and takes exactly that. */
    private void repeatCall() {
        ServerPlayer player = tough("giant_repeat");
        InkGiant giant = called(player);
        advance(20);
        giant.hurt(level.damageSources().playerAttack(player), 100000);
        check(until(100, giant::isRemoved), "the giant did not die");
        advance(2);
        player.getInventory().clearContent();
        burn(player);
        check(giants().isEmpty(), "a repeat call without Source worked");
        check(isBook(player.getMainHandItem()), "a refused call took the book");
        SourceJarTile[] jars = new SourceJarTile[2];
        for (int i = 0; i < 2; i++) {
            BlockPos at = brazier().offset(i == 0 ? -2 : 2, 0, 0);
            put(at, BlockRegistry.SOURCE_JAR.get().defaultBlockState());
            jars[i] = (SourceJarTile) level.getBlockEntity(at);
        }
        jars[0].setSource(3000);
        jars[1].setSource(1900);
        advance(2);
        burn(player);
        check(giants().isEmpty() && jars[0].getSource() + jars[1].getSource() == 4900, "a call with too little Source worked or took some");
        jars[1].setSource(3000);
        burn(player);
        check(giants().size() == 1, "a paid repeat call did not work");
        check(jars[0].getSource() + jars[1].getSource() == 1000, "a repeat call left " + (jars[0].getSource() + jars[1].getSource()) + " Source, not 1000");
        check(player.getMainHandItem().isEmpty(), "a paid repeat call did not take the book");
        // Its book drops now, so the next scene clears it away.
        giants().forEach(InkGiant::discard);
    }

    private void lostFight() {
        ServerPlayer player = tough("giant_lost");
        InkGiant giant = called(player);
        advance(20);
        logout(player);
        check(until(400, giant::isRemoved), "the giant stayed after every player left");
        advance(2);
        int books = lying(InkGiantSelfTest::isBook);
        check(books == 1, books + " books came back after a lost fight, not 1");
        check(lying(s -> s.is(InkGiantContent.BLANK_PAGE.get())) == 0, "a lost fight dropped loot");
    }

    /** Another mod lets no item into the world. The book then goes to the caller, also after a restart. */
    private void refusedBook() {
        ServerPlayer player = tough("giant_refused");
        InkGiant giant = called(player);
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> refuse = event -> {
            if (event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity) event.setCanceled(true);
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, refuse);
        try {
            giant.discard();
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(refuse);
        }
        check(lying(InkGiantSelfTest::isBook) == 0, "a refused book is in the world");
        var storage = level.getServer().overworld().getDataStorage();
        storage.set(OwedBooks.ID, OwedBooks.load(storage.computeIfAbsent(OwedBooks.FACTORY, OwedBooks.ID).save(new CompoundTag(), level.registryAccess()), level.registryAccess()));
        check(until(210, () -> held(player, InkGiantSelfTest::isBook) == 1), "a refused book did not come to its caller");
        advance(210);
        check(held(player, InkGiantSelfTest::isBook) + lying(InkGiantSelfTest::isBook) == 1, "a refused book came twice");
    }

    private void saveAndLoad() {
        InkGiant giant = called(tough("giant_save"));
        CompoundTag tag = new CompoundTag();
        giant.saveWithoutId(tag);
        InkGiant copy = InkGiantContent.INK_GIANT.get().create(level);
        copy.load(tag);
        copy.discard();
        check(lying(InkGiantSelfTest::isBook) == 1, "a loaded giant lost the book");
        copy.discard();
        check(lying(InkGiantSelfTest::isBook) == 1, "the book came back twice");
        giant.discard();
        check(lying(InkGiantSelfTest::isBook) == 2, "a giant removed by a command kept the book");
    }

    private void quillAndInk() {
        ServerPlayer player = tough("giant_quill");
        InkGiant giant = rooted(4);
        check(until(100, () -> lost(player) > 0), "the quill never hit");
        check(player.getLastDamageSource() != null && player.getLastDamageSource().getEntity() == giant, "something else hurt the player");
        check(until(200, () -> giant.action() == InkGiant.Action.SWEEP), "it never swept");
        float before = lost(player);
        check(until(20, () -> lost(player) > before), "the sweep did not hit");
        check(until(200, () -> player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)), "the ink did not slow the player");
        check(!giant.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "the ink slowed the giant");
    }

    private void cast(ServerPlayer player, AbstractSpellPart... spell) {
        mana(player).setMana(mana(player).getMaxMana());
        // Aims away from the giant, so the spell itself can't end the scene.
        book(player, player.getEyePosition().add(0, 4, 10), spell);
        advance(5);
    }

    private boolean writing(InkGiant giant, int ticks) {
        return until(ticks, () -> giant.action() == InkGiant.Action.WRITE);
    }

    private void spellCopy() {
        ServerPlayer player = tough("giant_copy");
        bigMana(player);
        InkGiant giant = rooted(10);
        cast(player, HARM);
        check(!writing(giant, 100), "it wrote a spell it heard once");
        cast(player, HARM);
        check(writing(giant, 60), "it did not write a spell it heard twice");
        check(lost(player) == 0, "the player was hurt before the copy flew");
        check(until(120, () -> lost(player) > 0), "the copy did not hit the player");
        check(player.getLastDamageSource() != null && player.getLastDamageSource().getEntity() == giant, "the copy did not count as the giant's");
        saw("the copy did {} damage", lost(player));
    }

    private void changedSpell() {
        ServerPlayer player = tough("giant_change");
        bigMana(player);
        InkGiant giant = rooted(10);
        advance(70);
        for (int i = 0; i < 3; i++) {
            cast(player, HARM);
            check(!writing(giant, 10), "it copied a spell that changed every time");
            cast(player, SNARE);
            check(!writing(giant, 10), "it copied a spell that changed every time");
        }
        cast(player, SNARE);
        check(writing(giant, 40), "it did not write the repeated spell");
        cast(player, HARM);
        check(giant.action() != InkGiant.Action.WRITE, "a new spell did not spoil the copy");
        check(!until(60, () -> player.hasEffect(ModPotions.SNARE_EFFECT)), "the spoiled copy still hit");
    }

    private void pages() {
        ServerPlayer player = tough("giant_pages");
        InkGiant giant = rooted(8);
        var around = new AABB(base).inflate(40);
        advance(40);
        check(level.getEntitiesOfClass(InkGiantPage.class, around).isEmpty(), "pages flew above half health");
        AuraHelper.drainFlux(level, giant.blockPosition(), 10000, false);
        float flux = AuraHelper.getFlux(level, giant.blockPosition());
        giant.setHealth(giant.getMaxHealth() * 0.4F);
        int count = InkGiantRules.get().pages().count();
        check(until(30, () -> level.getEntitiesOfClass(InkGiantPage.class, around).size() >= count), "no pages flew below half health");
        check(AuraHelper.getFlux(level, giant.blockPosition()) > flux, "no Flux leaked");
        boolean cut = until(60, () -> {
            var flying = level.getEntitiesOfClass(InkGiantPage.class, around);
            if (!flying.isEmpty()) {
                Vec3 at = flying.getFirst().position();
                player.moveTo(at.x, at.y - 0.5, at.z);
            }
            return player.getLastDamageSource() != null && player.getLastDamageSource().getDirectEntity() instanceof InkGiantPage;
        });
        check(cut, "a page went through the player");
        giant.discard();
        advance(3);
        check(level.getEntitiesOfClass(InkGiantPage.class, around).isEmpty(), "pages stayed without the giant");
    }
}
