package net.picklejar.epos.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.picklejar.epos.equipment.EquipmentSlotKind;
import net.picklejar.epos.equipment.Layering;
import net.picklejar.epos.equipment.PlayerEquipment;
import net.picklejar.epos.handler.ServerState;

public final class Search implements Container {
    private static final float FOUND = 0.4F;
    private static final double REACH = 4;
    private static final Map<UUID, Search> SEARCHES = ServerState.perServer(new HashMap<>());

    record Place(Supplier<ItemStack> get, Consumer<ItemStack> set, BooleanSupplier covered) {
        Place(Supplier<ItemStack> get, Consumer<ItemStack> set) {
            this(get, set, () -> false);
        }
    }

    private final LivingEntity victim;
    private final long until;
    private final List<Place> places;
    private final List<Boolean> hidden;
    private final Set<UUID> thieves = new HashSet<>();

    private Search(LivingEntity victim) {
        this.victim = victim;
        this.until = Downed.until(victim);
        List<Place> full = new ArrayList<>((victim instanceof Person person ? person.places() : places((Player) victim)).stream()
                .filter(place -> !place.get().get().isEmpty()).toList());
        Random random = new Random(victim.getUUID().getLeastSignificantBits() ^ until);
        Collections.shuffle(full, random);
        int found = found(full.size());
        Set<Place> seen = new HashSet<>(full.stream().filter(place -> !place.covered().getAsBoolean()).limit(found).toList());
        full = full.subList(0, Math.min(full.size(), SearchMenu.MOST));
        this.places = List.copyOf(full);
        this.hidden = full.stream().map(place -> !seen.contains(place)).toList();
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Search::onInteract);
    }

    static int found(int things) {
        return things == 0 ? 0 : Math.max(1, Math.round(things * FOUND));
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof LivingEntity victim) || !(victim instanceof Person || victim instanceof Player)
                || !victim.isAlive() || !Downed.is(victim) || event.getEntity().isSpectator()) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() == InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer player && !Downed.is(player)) {
            open(player, victim);
        }
    }

    public static void open(ServerPlayer player, LivingEntity victim) {
        long now = player.level().getGameTime();
        SEARCHES.values().removeIf(old -> old.until < now || old.victim.isRemoved());
        Search search = SEARCHES.computeIfAbsent(victim.getUUID(), id -> new Search(victim));
        if (search.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("search.epos.nothing"));
            return;
        }
        player.openMenu(new SimpleMenuProvider((id, inventory, opener) -> new SearchMenu(id, inventory, search, search.hidden),
                Component.translatable("search.epos.title", victim.getDisplayName())), buffer -> SearchMenu.write(buffer, search.hidden));
    }

    private static List<Place> places(Player player) {
        List<Place> places = new ArrayList<>();
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            int slot = i;
            EquipmentSlotKind worn = switch (i) {
                case 39 -> EquipmentSlotKind.HELMET;
                case 38 -> EquipmentSlotKind.CUIRASS;
                case 37 -> EquipmentSlotKind.GREAVES;
                case 36 -> EquipmentSlotKind.BOOTS;
                default -> null;
            };
            places.add(new Place(() -> inventory.getItem(slot), stack -> inventory.setItem(slot, stack),
                    () -> worn != null && Layering.wornOver(player, worn) != null));
        }
        PlayerEquipment equipment = PlayerEquipment.of(player);
        for (EquipmentSlotKind kind : EquipmentSlotKind.KEPT) {
            places.add(new Place(() -> equipment.get(kind), stack -> equipment.setItem(kind.keptIndex(), stack),
                    () -> Layering.wornOver(player, kind) != null));
        }
        return places;
    }

    void taken(Player thief, ItemStack stack) {
        if (thief instanceof ServerPlayer player && victim instanceof Person person && person.faction() != null && !person.outlaw()
                && !player.getAbilities().invulnerable) {
            Theft.robbed(person, player, stack);
        }
        if (thief instanceof ServerPlayer player && thieves.add(player.getUUID()) && victim instanceof Person person
                && person.faction() != null && !person.outlaw() && !player.getAbilities().invulnerable) {
            Quarrel.robbed(person, player);
        }
    }

    @Override
    public int getContainerSize() {
        return places.size();
    }

    @Override
    public boolean isEmpty() {
        return places.stream().allMatch(place -> place.get().get().isEmpty());
    }

    @Override
    public ItemStack getItem(int slot) {
        return hidden.get(slot) ? ItemStack.EMPTY : places.get(slot).get().get();
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack stack = getItem(slot);
        if (stack.isEmpty() || amount <= 0) {
            return ItemStack.EMPTY;
        }
        if (amount < stack.getCount()) {
            return stack.split(amount);
        }
        places.get(slot).set().accept(ItemStack.EMPTY);
        return stack;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return removeItem(slot, Integer.MAX_VALUE);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (!hidden.get(slot)) {
            places.get(slot).set().accept(stack);
        }
    }

    @Override
    public void setChanged() {
        if (victim instanceof Player player) {
            player.getInventory().setChanged();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return victim.isAlive() && !victim.isRemoved() && Downed.until(victim) == until && Downed.is(victim) && !Downed.is(player)
                && player.level() == victim.level() && player.distanceTo(victim) <= REACH;
    }

    @Override
    public void clearContent() {
    }
}
