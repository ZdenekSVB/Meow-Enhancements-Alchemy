package dev.meow.alchemy.book;

import dev.meow.alchemy.AlchemyBrewing;
import dev.meow.alchemy.AlchemyChain;
import dev.meow.alchemy.MeowAlchemy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;

/**
 * The recipe book (item e, "Kniha O-A P-B N-B S-A R-A K-A"): the Alchemist's Notebook opens with a right click as
 * a book with every potion the game can brew. The recipes are not written into the mod: the server walks the
 * brewing recipes from a water bottle (vanilla, this mod's and any data pack's or other mod's) and sends the
 * steps it found to the client, which lays them out as pages.
 */
public final class RecipeBook {
    /** One brewing round: from + reagent gives to. plan marks a step only the Potency plan brews (II → III). */
    public record Step(ItemStack from, ItemStack reagent, ItemStack to, boolean plan) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Step> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, Step::from, ItemStack.STREAM_CODEC, Step::reagent, ItemStack.STREAM_CODEC, Step::to,
            ByteBufCodecs.BOOL, Step::plan, Step::new);
    }

    /** Server → client: open the book for the notebook in this hand. */
    public record Open(int hand, List<Step> steps) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(MeowAlchemy.id("open_recipe_book"));
        static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Open::hand, Step.STREAM_CODEC.apply(ByteBufCodecs.list()), Open::steps, Open::new);
        @Override public Type<Open> type() { return TYPE; }

        public InteractionHand interactionHand() { return InteractionHand.values()[Math.clamp(hand, 0, 1)]; }
    }

    /** Longest route from a water bottle the book follows, in brewing rounds. */
    public static final int MAX_DEPTH = 8;

    private static List<Item> cachedReagents;
    private static List<Step> cached = List.of();

    private RecipeBook() {}

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(Open.TYPE, Open.CODEC);
    }

    public static void open(ServerPlayer player, InteractionHand hand) {
        ServerPlayNetworking.send(player, new Open(hand.ordinal(), steps(player.level())));
    }

    private static ItemStackTemplate key(ItemStack stack) { return ItemStackTemplate.fromNonEmptyStack(stack, 1); }

    /**
     * Every round that brews a drinkable potion on the way from water, the splash and lingering bottles made of
     * them, and the Potency plan's II → III. Worked out again only when the recipes change.
     */
    public static List<Step> steps(ServerLevel level) {
        var reagents = AlchemyChain.reagents(level);
        if (reagents == cachedReagents) return cached;
        var steps = new ArrayList<Step>();
        var seen = new HashSet<ItemStackTemplate>();
        record Node(ItemStack state, int depth) {}
        var queue = new ArrayDeque<Node>();
        var water = AlchemyChain.water();
        seen.add(key(water));
        queue.add(new Node(water, 0));
        while (!queue.isEmpty()) {
            var node = queue.poll();
            var state = node.state();
            for (var reagent : reagents) {
                var next = brew(level, state, reagent);
                if (next == null) continue;
                steps.add(new Step(state, new ItemStack(reagent), next, false));
                if (next.is(Items.POTION)) {
                    if (node.depth() + 1 < MAX_DEPTH && seen.add(key(next))) queue.add(new Node(next, node.depth() + 1));
                } else if (next.is(Items.SPLASH_POTION)) {
                    for (var second : reagents) {
                        var lingering = brew(level, next, second);
                        if (lingering != null && lingering.is(Items.LINGERING_POTION))
                            steps.add(new Step(next, new ItemStack(second), lingering, false));
                    }
                }
            }
            if (AlchemyBrewing.canAmplify(state))
                steps.add(new Step(state, new ItemStack(Items.GLOWSTONE_DUST), AlchemyBrewing.amplify(state).copyWithCount(1), true));
        }
        cached = List.copyOf(steps);
        cachedReagents = reagents;
        return cached;
    }

    private static ItemStack brew(ServerLevel level, ItemStack state, Item reagent) {
        var next = AlchemyBrewing.result(level, null, state, new ItemStack(reagent));
        return next == null || next.isEmpty() ? null : next.copyWithCount(1);
    }
}
