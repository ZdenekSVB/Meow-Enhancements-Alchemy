package dev.meow.alchemy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * The Alchemist's Notebook: it sits in the slot the Chain plan opens and counts every brewed
 * bottle a player takes out of the stand. A potion brewed often enough (5, 10 or 15 times by
 * difficulty) is recorded and the Chain can brew it on its own.
 */
public final class AlchemyNotebook {
    public record Entry(ItemStackTemplate potion, int count) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStackTemplate.CODEC.fieldOf("potion").forGetter(Entry::potion),
            Codec.INT.fieldOf("count").forGetter(Entry::count)
        ).apply(i, Entry::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
            ItemStackTemplate.STREAM_CODEC, Entry::potion, ByteBufCodecs.VAR_INT, Entry::count, Entry::new);

        public ItemStack stack() { return potion.create(); }

        public int needed() { return threshold(stack()); }

        public boolean recorded() { return count >= needed(); }
    }

    public record BrewLog(List<Entry> entries) {
        public static final BrewLog EMPTY = new BrewLog(List.of());
        static final Codec<BrewLog> CODEC = Entry.CODEC.listOf().xmap(BrewLog::new, BrewLog::entries);
        static final StreamCodec<RegistryFriendlyByteBuf, BrewLog> STREAM_CODEC =
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list()).map(BrewLog::new, BrewLog::entries);

        public BrewLog { entries = List.copyOf(entries); }
    }

    public static final DataComponentType<BrewLog> BREW_LOG = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
        MeowAlchemy.id("brew_log"), DataComponentType.<BrewLog>builder().persistent(BrewLog.CODEC)
            .networkSynchronized(BrewLog.STREAM_CODEC).build());

    /** A right click opens the notebook as the recipe book (item e, "K-A"). */
    public static final Item ITEM = Registry.register(BuiltInRegistries.ITEM, MeowAlchemy.id("alchemist_notebook"),
        new Item(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, MeowAlchemy.id("alchemist_notebook")))
            .stacksTo(1).component(BREW_LOG, BrewLog.EMPTY)) {
            @Override
            public InteractionResult use(Level level, Player player, InteractionHand hand) {
                if (player instanceof ServerPlayer server) dev.meow.alchemy.book.RecipeBook.open(server, hand);
                return InteractionResult.SUCCESS;
            }
        });

    /** Base difficulty (0 easy, 1 medium, 2 hard) by potion name; anything not listed is medium. */
    private static final Set<String> EASY = Set.of("water", "mundane", "thick", "awkward", "swiftness", "night_vision",
        "leaping", "fire_resistance", "water_breathing", "healing", "slowness", "weakness", "poison", "saturation", "hunger", "glowing");
    private static final Set<String> HARD = Set.of("levitation", "resistance", "health_boost", "darkness");

    private AlchemyNotebook() {}

    static void init() {}

    public static BrewLog log(ItemStack notebook) {
        return notebook.getOrDefault(BREW_LOG, BrewLog.EMPTY);
    }

    /** Whether a brewed bottle can be written down: any named potion, but not a mix. */
    public static boolean recordable(ItemStack potion) {
        var contents = potion.get(DataComponents.POTION_CONTENTS);
        if (!AlchemyBrewing.isMixable(potion) || contents == null) return false;
        if (contents.customName().map(AlchemyBrewing.MIXED_NAME::equals).orElse(false)) return false;
        return contents.potion().isPresent() || contents.customName().isPresent();
    }

    /** Adds one brewed bottle to the notebook. */
    public static void record(ItemStack notebook, ItemStack potion) {
        if (!notebook.is(ITEM) || !recordable(potion)) return;
        var key = ItemStackTemplate.fromNonEmptyStack(potion, 1);
        var entries = new ArrayList<>(log(notebook).entries());
        boolean found = false;
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).potion().equals(key)) {
                entries.set(i, new Entry(key, entries.get(i).count() + 1));
                found = true;
                break;
            }
        }
        if (!found) entries.add(new Entry(key, 1));
        notebook.set(BREW_LOG, new BrewLog(entries));
    }

    /** The recorded entry for this potion, if the notebook has written it down. */
    public static boolean isRecorded(ItemStack notebook, ItemStack potion) {
        if (!recordable(potion)) return false;
        var key = ItemStackTemplate.fromNonEmptyStack(potion, 1);
        for (var entry : log(notebook).entries()) if (entry.potion().equals(key)) return entry.recorded();
        return false;
    }

    /** 0 easy, 1 medium, 2 hard: the potion's base plus one step for long/II, one for splash/lingering, two for III. */
    public static int tier(ItemStack potion) {
        var contents = potion.get(DataComponents.POTION_CONTENTS);
        if (contents == null) return 1;
        String name = contents.potion().map(p -> p.value().name()).orElseGet(() -> contents.customName().orElse(""));
        String id = contents.potion().flatMap(p -> p.unwrapKey()).map(k -> k.identifier().getPath()).orElse("");
        name = name.substring(name.lastIndexOf('.') + 1);
        int tier = EASY.contains(name) ? 0 : HARD.contains(name) ? 2 : 1;
        int amplifier = 0;
        for (var effect : contents.getAllEffects()) amplifier = Math.max(amplifier, effect.getAmplifier());
        if (amplifier >= 2) tier += 2;
        else if (amplifier == 1 || id.startsWith("long_")) tier += 1;
        if (potion.is(Items.SPLASH_POTION) || potion.is(Items.LINGERING_POTION)) tier += 1;
        return Math.min(2, tier);
    }

    /** How many bottles have to be brewed by hand before the Chain knows the potion. */
    public static int threshold(ItemStack potion) { return AlchemyConfig.gameplay().chainBrews(tier(potion)); }
}
