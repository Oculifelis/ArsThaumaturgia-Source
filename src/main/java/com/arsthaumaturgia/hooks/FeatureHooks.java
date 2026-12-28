package com.arsthaumaturgia.hooks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.concurrent.atomic.AtomicBoolean;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import org.objectweb.asm.Handle;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * The hooks one feature each depends on. One that no longer fits its target leaves the game running with only that
 * feature off, so this checks after loading that every hook is really in place and says which are not.
 */
public final class FeatureHooks implements IMixinConfigPlugin {
    private static final Logger LOG = LoggerFactory.getLogger("ars_thaumaturgia/hooks");
    private static final String PACKAGE = "com.arsthaumaturgia.mixin.";

    /** What stops working without the hook. A gate is a research or cost check, so players get something free without it. */
    private record Feature(String name, boolean gate, String mod, boolean client) {
        Feature(String name, boolean gate) {
            this(name, gate, null, false);
        }

        Feature(String name, boolean gate, String mod) {
            this(name, gate, mod, false);
        }
    }

    private static final Map<String, Feature> FEATURES = new TreeMap<>(Map.ofEntries(
            Map.entry("AnnotatedCodexMixin", new Feature("Annotated Codex research", false)),
            Map.entry("ApparatusResearchMixin", new Feature("research check on Enchanting Apparatus crafts", true)),
            Map.entry("ArmorUpgradeMixin", new Feature("Brass Mage Robes refusing armor tier upgrades", false)),
            Map.entry("ArsSpellPaymentMixin", new Feature("Vis-Tapped savings, resonance and Wisp refunds on Ars spells", false)),
            Map.entry("BindingRitualResearchMixin", new Feature("research check on binding a Wisp or a Pech", true)),
            Map.entry("CastRunAccessor", new Feature("Ars spells cast from a Source Focus", false)),
            Map.entry("EnchanterResearchMixin", new Feature("research check on Deep Reserve and Wellspring", true, "thaumaturgictinkerer")),
            Map.entry("FamiliarScriptResearchMixin", new Feature("research check on Wisp and Pech familiar scripts", true)),
            Map.entry("GlyphMixin", new Feature("research check on learning glyphs", true)),
            Map.entry("GolemPickupMixin", new Feature("Source and tablets of a golem picked up inside a Containment Jar", false)),
            Map.entry("ImbuementResearchMixin", new Feature("research check on essences from Vis Crystals", true)),
            Map.entry("InfusedGrainMixin", new Feature("Source from growing Infused Grain", false, "thaumaturgictinkerer")),
            Map.entry("InfusionSourceMixin", new Feature("Source cost of infusions", true)),
            Map.entry("InfusionSurgeMixin", new Feature("Source surges from unstable infusions", false)),
            Map.entry("LastHurtAccessor", new Feature("hurt cooldown kept under spells of spell-holding gear", false)),
            Map.entry("flail.FlailChainMixin", new Feature("the Prism Flail's chain of links", false, null, true)),
            Map.entry("flail.ShownFlailAccessor", new Feature("the Prism Flail's chain of links", false, null, true)),
            Map.entry("LanceTurnMixin", new Feature("raising the Sourcewood Lance", false, null, true)),
            Map.entry("ThrownRingBodyMixin", new Feature("a thrown Trail Chakram leaving the hand in third person", false, null, true)),
            Map.entry("ThrownRingHandMixin", new Feature("a thrown Trail Chakram leaving the hand in first person", false, null, true)),
            Map.entry("JarCaptureResearchMixin", new Feature("research check on the Ritual of Containment", true)),
            Map.entry("MobJarResearchMixin", new Feature("research check on Containment Jars", true)),
            Map.entry("NodeManipulatorMixin", new Feature("Sourcebloom Node Focus", false, "thaumaturgicbases")),
            Map.entry("RevealingThreadMixin", new Feature("Thread of Revealing", false)),
            Map.entry("RevolverFrameMixin", new Feature("Mana and Source costs of the revolver frames", true, "thaumaturgicbases")),
            Map.entry("RitualBrazierResearchMixin", new Feature("research check on rituals", true)),
            Map.entry("RitualCandleMixin", new Feature("candles around a Ritual Brazier", false)),
            Map.entry("SaplingBoostMixin", new Feature("saplings growing faster by boosting soil", false)),
            Map.entry("ScribesTileMixin", new Feature("research check at the Scribe's Table", true)),
            Map.entry("SoulSiphonMixin", new Feature("Soul Aspects from Containment Jars", false)),
            Map.entry("SourceFocusSpellMixin", new Feature("Vis affinity of older Source Foci", false)),
            Map.entry("SourceFocusValidationMixin", new Feature("binding Ars spells to a Source Focus", false)),
            Map.entry("SpellCrossbowMixin", new Feature("Vis kept in a loaded Spell Crossbow", false)),
            Map.entry("SummonRitualMobsMixin", new Feature("taint and Crimson Cult summoning rituals", false)),
            Map.entry("ThaumaturgeSpellEngineMixin", new Feature("Ars spells cast from a Source Focus, Mana-Channel and Vis resonance", false)),
            Map.entry("ThaumaturgeSpellPricingMixin", new Feature("Essentia Siphon on a Source Focus and Source Bloom refunds", false)),
            Map.entry("VolcanicFeederMixin", new Feature("lava sources feeding a Volcanic Sourcelink", false)),
            Map.entry("serpent.SerpentCallMixin", new Feature("calling the Archwood Serpent with the Ritual of Wilden Summoning", false))));

    /** An injected method, and the target methods it has to be called from. Empty when a call from anywhere will do. */
    private record Handler(String name, List<String> callers) {}

    private record Applied(ClassNode target, List<Handler> handlers) {}

    // Class loading fills these from any thread. Never guard them with a lock that is held while a class loads:
    // the mixin processor has its own lock, and taking the two in opposite orders hangs the game.
    private static final Map<String, String> TARGETS = new ConcurrentHashMap<>();
    private static final Map<String, Applied> APPLIED = new ConcurrentHashMap<>();
    private static final Set<String> MISSING = new ConcurrentSkipListSet<>();
    private static final AtomicBoolean VERIFIED = new AtomicBoolean();

    /** False once a check found the hook missing. */
    public static boolean ok(String mixin) {
        return !MISSING.contains(mixin);
    }

    /** Names of the missing checks on research and costs. */
    public static List<String> missingGates() {
        return MISSING.stream().map(FEATURES::get).filter(Feature::gate).map(Feature::name).toList();
    }

    /** Hooks that were looked at, for the tests. */
    public static Set<String> known() {
        return FEATURES.keySet();
    }

    /** Loads every hooked class and writes a line for each hook that is not in place. Only the first call does anything. */
    public static void verify() {
        if (!VERIFIED.compareAndSet(false, true)) return;
        FEATURES.forEach((mixin, feature) -> {
            if (feature.mod() != null && !ModList.get().isLoaded(feature.mod())) return;
            if (feature.client() && !FMLEnvironment.dist.isClient()) return;
            String problem = problem(mixin);
            if (problem == null) return;
            MISSING.add(mixin);
            if (feature.gate()) LOG.error("Turned off: {}. {}", feature.name(), problem);
            else LOG.warn("Turned off: {}. {}", feature.name(), problem);
        });
        APPLIED.clear();
    }

    private static String problem(String mixin) {
        String target = TARGETS.get(mixin);
        if (target == null) return mixin + " found no class to hook.";
        try {
            Class.forName(target, false, FeatureHooks.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return "Could not load " + target + " (" + e + ").";
        }
        Applied applied = APPLIED.get(mixin);
        if (applied == null) return mixin + " was not applied to " + target + ".";
        List<String> dead = unused(applied.target(), applied.handlers());
        return dead.isEmpty() ? null : mixin + " no longer fits " + target + ": " + String.join(", ", dead) + ".";
    }

    /** The handlers nothing in the class calls, or that one of their target methods does not call. */
    private static List<String> unused(ClassNode target, List<Handler> handlers) {
        List<String> dead = new ArrayList<>();
        for (Handler handler : handlers) {
            if (handler.callers().isEmpty()) {
                if (!called(target, null, handler.name())) dead.add(handler.name());
                continue;
            }
            for (String caller : handler.callers()) {
                if (!called(target, caller, handler.name())) dead.add(handler.name() + " in " + caller);
            }
        }
        return dead;
    }

    /** Whether the named method, or any method when that is null, calls the handler. */
    private static boolean called(ClassNode target, String caller, String handler) {
        for (MethodNode method : target.methods) {
            if (caller != null && !method.name.equals(caller)) continue;
            for (AbstractInsnNode insn : method.instructions) {
                if (insn instanceof MethodInsnNode call) {
                    if (call.owner.equals(target.name) && named(call.name, handler)) return true;
                } else if (insn instanceof InvokeDynamicInsnNode dynamic) {
                    for (Object arg : dynamic.bsmArgs) {
                        if (arg instanceof Handle handle && named(handle.getName(), handler)) return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean named(String merged, String handler) {
        return merged.equals(handler) || merged.endsWith("$" + handler);
    }

    /** Names of the methods in a mixin that are injected into calls. */
    private static List<Handler> handlers(ClassNode mixin) {
        List<Handler> out = new ArrayList<>();
        for (MethodNode method : mixin.methods) {
            if (method.visibleAnnotations == null) continue;
            for (AnnotationNode annotation : method.visibleAnnotations) {
                if (annotation.desc.startsWith("Lorg/spongepowered/asm/mixin/injection/")
                        || annotation.desc.startsWith("Lcom/llamalad7/mixinextras/injector/")) {
                    out.add(new Handler(method.name, callers(annotation)));
                    break;
                }
            }
        }
        return out;
    }

    /** The target methods of an injector that lists several, since losing one of them would otherwise go unseen. */
    private static List<String> callers(AnnotationNode annotation) {
        if (annotation.values == null) return List.of();
        for (int i = 0; i + 1 < annotation.values.size(); i += 2) {
            if (!"method".equals(annotation.values.get(i)) || !(annotation.values.get(i + 1) instanceof List<?> names)) continue;
            if (names.size() < 2) return List.of();
            return names.stream().map(name -> name.toString().split("\\(", 2)[0]).toList();
        }
        return List.of();
    }

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        TARGETS.put(mixinClassName.substring(PACKAGE.length()), targetClassName);
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        APPLIED.put(mixinClassName.substring(PACKAGE.length()), new Applied(targetClass, handlers(mixinInfo.getClassNode(0))));
    }
}
