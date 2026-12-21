package org.brahypno.noonworld;

import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

/** Read only the stack's own modifiers and spells. Never sample the wearer's effective attributes. */
final class MagicAspectRules {
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private static final String IRON = "irons_spellbooks";
    private static final boolean HAS_IRON = ModList.get().isLoaded(IRON);
    private static final IronSpells SPELLS = HAS_IRON ? IronSpells.load() : null;
    private static final Goety GOETY = ModList.get().isLoaded("goety") ? Goety.load() : null;
    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();

    private MagicAspectRules() {}

    static void apply(ItemStack stack, Map<Aspect, Integer> result) {
        for (var slot : SLOTS) {
            if (!HAS_IRON && slot != EquipmentSlot.MAINHAND) continue;
            var modifiers = stack.getAttributeModifiers(slot);
            for (var attribute : modifiers.keySet()) {
                var entries = modifiers.get(attribute);
                if (attribute == Attributes.ATTACK_DAMAGE && slot == EquipmentSlot.MAINHAND) {
                    // AttributeInstance clamps attack damage before swordEdge sees it.
                    for (var entry : entries) {
                        if (entry.getAmount() == Double.POSITIVE_INFINITY) {
                            result.merge(Aspect.EDGE, 49, Math::max);
                        }
                    }
                }
                if (!HAS_IRON) continue;
                var key = BuiltInRegistries.ATTRIBUTE.getKey(attribute);
                if (key == null || !IRON.equals(key.getNamespace())) continue;
                var path = key.getPath();
                boolean mana = path.equals("max_mana");
                if (!mana && !path.endsWith("_spell_power")) continue;
                var instance = new AttributeInstance(attribute, ignored -> {});
                for (var entry : entries) {
                    if (!instance.hasModifier(entry)) instance.addTransientModifier(entry);
                }
                double gain = instance.getValue() - attribute.getDefaultValue();
                if (entries.stream().anyMatch(m -> m.getAmount() == Double.POSITIVE_INFINITY)) {
                    gain = Double.POSITIVE_INFINITY;
                }
                if (mana) merge(result, Aspect.LANTERN, manaLevel(gain));
                else merge(result, school(path.substring(0, path.length() - "_spell_power".length())), powerLevel(gain));
            }
        }
        if (SPELLS != null && stack.hasTag() && stack.getTag().contains("ISB_Spells")) SPELLS.apply(stack, result);
        if (GOETY != null) GOETY.apply(stack, result);
    }

    static int manaLevel(double mana) {
        if (mana == Double.POSITIVE_INFINITY) return 49;
        return mana > 0 ? Math.min(12, 1 + Math.max(0, Math.getExponent(mana / 25))) : 0;
    }

    static int powerLevel(double gain) {
        if (gain == Double.POSITIVE_INFINITY) return 49;
        if (gain <= 0 || Double.isNaN(gain)) return 0;
        return gain >= .50 - 1e-7 ? 4 : gain >= .25 - 1e-7 ? 3 : gain >= .10 - 1e-7 ? 2 : 1;
    }

    static Aspect school(String id) {
        return switch (id) {
            case "fire", "nether" -> Aspect.FORGE;
            case "ice", "frost", "necromancy" -> Aspect.WINTER;
            case "lightning", "wind", "storm" -> Aspect.SKY;
            case "holy" -> Aspect.HEART;
            case "ender", "evocation", "ill" -> Aspect.KNOCK;
            case "blood" -> Aspect.GRAIL;
            case "nature", "wild" -> Aspect.NECTAR;
            case "eldritch", "abyss", "void" -> Aspect.MOON;
            case "geomancy" -> Aspect.SCALE;
            default -> null;
        };
    }

    private static void merge(Map<Aspect, Integer> result, Aspect aspect, int value) {
        if (aspect != null && value > 0) result.merge(aspect, value, Math::max);
    }

    // Cache the optional API handles, never a mutable stack's spell list.
    private record IronSpells(Method get, Method active, Method spell, Method level, Method schoolType, Method id) {
        static IronSpells load() {
            String api = "io.redspace.ironsspellbooks.api.spells.";
            try {
                var container = Class.forName(api + "ISpellContainer");
                var data = Class.forName(api + "SpellData");
                return new IronSpells(container.getMethod("get", ItemStack.class), container.getMethod("getActiveSpells"),
                        data.getMethod("getSpell"), data.getMethod("getLevel"),
                        Class.forName(api + "AbstractSpell").getMethod("getSchoolType"),
                        Class.forName(api + "SchoolType").getMethod("getId"));
            } catch (ReflectiveOperationException | LinkageError e) {
                LOG.warn("Iron's spell container API unavailable", e);
                return null;
            }
        }

        void apply(ItemStack stack, Map<Aspect, Integer> result) {
            try {
                for (Object data : (Iterable<?>) active.invoke(get.invoke(null, stack.copy()))) {
                    Object type = schoolType.invoke(spell.invoke(data));
                    if (type == null) continue;
                    var key = (ResourceLocation) id.invoke(type);
                    int rank = (int) level.invoke(data);
                    if (rank > 0 && key != null && IRON.equals(key.getNamespace())) {
                        merge(result, school(key.getPath()), Math.min(4, 1 + (rank - 1) / 3));
                    }
                }
            } catch (ReflectiveOperationException | LinkageError e) {
                LOG.debug("Could not read stored spells on {}", stack.getItem(), e);
            }
        }
    }

    private record Goety(Class<?> focus, Class<?> wand, Method spell, Method type, Method wandType, Method socket) {
        static Goety load() {
            String api = "com.Polarice3.Goety.api.";
            try {
                var focus = Class.forName(api + "items.magic.IFocus");
                var wand = Class.forName(api + "items.magic.IWand");
                return new Goety(focus, wand, focus.getMethod("getSpell"),
                        Class.forName(api + "magic.ISpell").getMethod("getSpellType"),
                        wand.getMethod("getSpellType"), wand.getMethod("getFocus", ItemStack.class));
            } catch (ReflectiveOperationException | LinkageError e) {
                LOG.warn("Goety spell type API unavailable", e);
                return null;
            }
        }

        void apply(ItemStack stack, Map<Aspect, Integer> result) {
            try {
                var item = stack.getItem();
                if (wand.isInstance(item)) {
                    add(result, wandType.invoke(item), 3);
                    if (!stack.hasTag()) return;
                    var inserted = (ItemStack) socket.invoke(null, stack.copy());
                    if (inserted == null || inserted.isEmpty()) return;
                    item = inserted.getItem();
                }
                if (focus.isInstance(item)) {
                    Object magic = spell.invoke(item);
                    if (magic != null) add(result, type.invoke(magic), 2);
                }
            } catch (ReflectiveOperationException | LinkageError e) {
                LOG.debug("Could not read Goety spell type on {}", stack.getItem(), e);
            }
        }

        private static void add(Map<Aspect, Integer> result, Object type, int amount) {
            if (type instanceof Enum<?> value) {
                merge(result, school(value.name().toLowerCase(java.util.Locale.ROOT)), amount);
            }
        }
    }
}
