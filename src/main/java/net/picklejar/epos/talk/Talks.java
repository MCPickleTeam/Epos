package net.picklejar.epos.talk;

import net.picklejar.epos.trade.Coin;
import net.picklejar.epos.faction.Factions;
import net.picklejar.epos.faction.Villages;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.epos.Epos;
import net.picklejar.epos.combat.CombatMode;
import net.picklejar.epos.entity.Captivity;
import net.picklejar.epos.entity.Justice;
import net.picklejar.epos.entity.Losses;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.entity.Surrender;
import net.picklejar.epos.entity.Theft;
import net.picklejar.epos.faction.FactionLore;
import net.picklejar.epos.faction.Reputation;
import net.picklejar.epos.skills.Skill;
import net.picklejar.epos.skills.Skills;
import net.picklejar.epos.trade.Shop;
import net.picklejar.epos.handler.ServerState;
import net.picklejar.epos.network.TalkS2C;
import net.picklejar.epos.network.TradeC2S;
import net.picklejar.epos.network.TradeS2C;
import org.jspecify.annotations.Nullable;

public final class Talks {
    private static final double EARSHOT = 6;
    private static final Map<UUID, Talk> TALKS = ServerState.perServer(new HashMap<>());

    private static final class Talk {
        private final Person person;
        private final Map<String, Dialogue.Node> nodes;
        private final Set<String> asked = new HashSet<>();
        private Hearsay hearsay = Hearsay.NOTHING;
        private List<Dialogue.Choice> choices = List.of();
        private boolean answered = true;
        private boolean trading;
        private List<Shop.Lot> goods = List.of();
        private List<Shop.Lot> belongings = List.of();
        private Shop.@Nullable Deal deal;
        private int stands;

        private Talk(Person person, Map<String, Dialogue.Node> nodes) {
            this.person = person;
            this.nodes = nodes;
        }
    }

    private static final float COMMONPLACE = 0.25F;
    private static final float SPEECH_TRUST = 1.5F;
    private static final int PASSED_XP = 30;
    private static final int HARD_XP = 10;

    private Talks() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(Dialogue::registries);
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                Talk talk = TALKS.get(player.getUUID());
                if (talk != null && !holds(player, talk.person)) {
                    end(player);
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> TALKS.remove(event.getEntity().getUUID()));
    }

    private static boolean holds(ServerPlayer player, Person person) {
        return player.isAlive() && !player.isSpectator() && player.hurtTime == 0 && person.isAlive() && !person.isRemoved() && person.hurtTime == 0
                && person.getTarget() == null && !Captivity.helpless(person) && !Captivity.bound(player) && person.level() == player.level() && person.distanceTo(player) <= EARSHOT;
    }

    public static @Nullable Player with(Person person) {
        return TALKS.entrySet().stream().filter(entry -> entry.getValue().person == person).findFirst()
                .map(entry -> person.level().getPlayerByUUID(entry.getKey())).orElse(null);
    }

    public static void open(ServerPlayer player, Person person) {
        if (TALKS.containsKey(player.getUUID()) || CombatMode.in(player) || !holds(player, person)) {
            return;
        }
        if (with(person) != null) {
            person.voice().bark("busy");
            return;
        }
        if (fine(player, person) > 0 && accost(player, person)) {
            return;
        }
        Component greeting = person.voice().greeting(player);
        if (greeting == null) {
            return;
        }
        Talk talk = new Talk(person, Dialogue.of(player.registryAccess(), person.dialogue()).nodes());
        TALKS.put(player.getUUID(), talk);
        person.voice().met(player);
        send(player, talk, greeting, TalkS2C.Stage.THINKS);
        Hearsay.of(person).thenAcceptAsync(hearsay -> {
            if (TALKS.get(player.getUUID()) == talk) {
                talk.hearsay = hearsay;
                offer(player, talk, Dialogue.START, greeting);
            }
        }, player.level().getServer());
    }

    public static boolean accost(ServerPlayer player, Person guard) {
        return confront(player, guard, Dialogue.OFFENCE);
    }

    public static boolean inspect(ServerPlayer player, Person guard) {
        return confront(player, guard, Dialogue.BAG);
    }

    public static boolean lawful(Person person) {
        return Dialogue.of(person.registryAccess(), person.dialogue()).nodes().containsKey(Dialogue.OFFENCE);
    }

    public static boolean confront(ServerPlayer player, Person guard, String node) {
        Map<String, Dialogue.Node> nodes = Dialogue.of(player.registryAccess(), guard.dialogue()).nodes();
        if (!nodes.containsKey(node) || TALKS.containsKey(player.getUUID()) || with(guard) != null || !holds(player, guard)) {
            return false;
        }
        Talk talk = new Talk(guard, nodes);
        List<Dialogue.Line> lines = nodes.get(node).lines().stream().filter(line -> sayable(player, talk, line)).toList();
        if (lines.isEmpty()) {
            return false;
        }
        TALKS.put(player.getUUID(), talk);
        guard.voice().met(player);
        offer(player, talk, node, talk.hearsay.words(pick(lines, guard)));
        return true;
    }

    private static int fine(ServerPlayer player, Person person) {
        return person.outlaw() ? Surrender.ransom(person, player) : Villages.of(player.level()).fine(person.village(), player);
    }

    private static boolean settles(ServerPlayer player, Person guard, Dialogue.Settles how) {
        int fine = fine(player, guard);
        switch (how) {
            case PAYS -> {
                if (!Coin.take(player, Coin.worth(Factions.of(player.registryAccess()), guard.faction()), fine, guard.faction())) {
                    return false;
                }
                cleared(player, guard);
            }
            case FORGIVEN -> cleared(player, guard);
            case SEARCHED -> {
                return Theft.searched(player, guard);
            }
            case TRUSTED -> Losses.of(player.level()).searched(guard.village(), player);
            case SERVES -> {
                end(player);
                return Justice.sentence(player, guard);
            }
            case RESISTS -> {
                end(player);
                guard.voice().bark("resist");
                Surrender.defied(guard, player);
            }
        }
        return true;
    }

    private static void cleared(ServerPlayer player, Person person) {
        if (person.outlaw()) {
            Surrender.paid(person);
        } else {
            Villages.of(player.level()).fine(person.village(), player, 0);
            Theft.returned(player, person.village());
        }
    }

    public static void choose(ServerPlayer player, int person, int index) {
        Talk talk = TALKS.get(player.getUUID());
        if (talk == null || talk.person.getId() != person) {
            return;
        }
        if (index < 0) {
            end(player);
            return;
        }
        if (talk.trading || talk.answered || index >= talk.choices.size()) {
            return;
        }
        Dialogue.Choice choice = talk.choices.get(index);
        if (choice.opens().isPresent()) {
            talk.trading = true;
            spread(player, talk, "open");
            return;
        }
        talk.asked.add(choice.say());
        boolean passed = choice.check().map(check -> passes(player, talk.person, check)).orElse(true)
                && choice.settles().map(how -> settles(player, talk.person, how)).orElse(true);
        String to = passed ? choice.to().orElse("") : choice.check().map(Dialogue.Check::fails).orElse("");
        if (talk.person.once(player, choice.say())) {
            talk.person.think(player, passed ? choice.pleases() : -choice.offends());
            if (passed) {
                choice.check().filter(check -> check.skill().isPresent() || !check.opinion().equals(Dialogue.Range.ANY)).ifPresent(check -> Skills.gain(player, Skill.SPEECH, PASSED_XP + HARD_XP * check.level()));
            }
        }
        if (to.isEmpty()) {
            end(player);
            return;
        }
        List<Dialogue.Line> lines = talk.nodes.get(to).lines().stream().filter(line -> sayable(player, talk, line)).toList();
        if (lines.isEmpty()) {
            end(player);
            return;
        }
        Dialogue.Line line = pick(lines, talk.person);
        if (talk.nodes.get(to).borders()) {
            FactionLore.taught(player, talk.person.faction());
        }
        FactionLore.hear(player, talk.hearsay.tellsOf(line));
        offer(player, talk, to, talk.hearsay.words(line));
    }

    public static void trade(ServerPlayer player, TradeC2S packet) {
        Talk talk = TALKS.get(player.getUUID());
        if (talk == null || !talk.trading || talk.person.getId() != packet.person()) {
            return;
        }
        if (packet.leaves()) {
            talk.trading = false;
            offer(player, talk, Dialogue.START, said(talk.person, "bye"));
            return;
        }
        Map<Shop.Lot, Integer> takes = picked(talk.goods, packet.takes());
        Map<Shop.Lot, Integer> gives = picked(talk.belongings, packet.gives());
        if (takes == null || gives == null) {
            spread(player, talk, "gone");
            return;
        }
        Shop.Deal deal = new Shop.Deal(takes, gives);
        if (!deal.equals(talk.deal)) {
            talk.deal = deal;
            talk.stands = deal.asked();
        }
        String answer = talk.person.shop().deal(player, talk.person, deal, talk.stands, packet.offer());
        switch (answer) {
            case "done", "gone", "insulted" -> spread(player, talk, answer);
            case "more" -> {
                talk.stands = Shop.counter(player, talk.person, deal, talk.stands);
                answer(player, talk, answer, false);
            }
            default -> answer(player, talk, answer, false);
        }
    }

    private static @Nullable Map<Shop.Lot, Integer> picked(List<Shop.Lot> lots, List<TradeC2S.Pick> picks) {
        Map<Shop.Lot, Integer> picked = new HashMap<>();
        for (TradeC2S.Pick pick : picks) {
            if (pick.index() < 0 || pick.index() >= lots.size()) {
                return null;
            }
            Shop.Lot lot = lots.get(pick.index());
            if (lot.tenths() <= 0 || pick.count() <= 0 || pick.count() > lot.most() || picked.put(lot, pick.count()) != null) {
                return null;
            }
        }
        return picked;
    }

    private static void spread(ServerPlayer player, Talk talk, String occasion) {
        Shop shop = talk.person.shop();
        talk.goods = shop.goods(player, talk.person, talk.person.wares());
        talk.belongings = shop.belongings(player, talk.person, talk.person.wares());
        talk.deal = null;
        talk.stands = 0;
        answer(player, talk, occasion, true);
    }

    private static void answer(ServerPlayer player, Talk talk, String occasion, boolean fresh) {
        PacketDistributor.sendToPlayer(player, new TradeS2C(talk.person.getId(), said(talk.person, occasion), Shop.money(player, talk.person), talk.person.shop().purse(),
                laid(talk.goods), laid(talk.belongings), fresh, talk.stands, talk.person.shop().patience(player)));
    }

    private static List<TradeS2C.Good> laid(List<Shop.Lot> lots) {
        return lots.stream().map(lot -> new TradeS2C.Good(lot.stack(), lot.tenths(), lot.most())).toList();
    }

    private static Component said(Person person, String occasion) {
        return Component.translatable("trade.epos." + occasion + "." + (1 + person.getRandom().nextInt(2)));
    }

    static Dialogue.Line pick(List<Dialogue.Line> lines, Person person) {
        List<Dialogue.Line> own = lines.stream().filter(line -> !line.natures().isEmpty()).toList();
        List<Dialogue.Line> from = own.isEmpty() || own.size() < lines.size() && person.getRandom().nextFloat() < COMMONPLACE ? lines : own;
        return from.get(person.getRandom().nextInt(from.size()));
    }

    static boolean suits(Player player, Person person, Dialogue.Line line) {
        return (line.natures().isEmpty() || person.nature() != null && line.natures().contains(person.nature()))
                && line.opinion().has(person.attitude(player)) && line.met().has(person.met(player))
                && line.reputation().has(Reputation.of(player, person.faction()));
    }

    private static float trust(Player player, Person person) {
        return person.attitude(player) + SPEECH_TRUST * (Skills.level(player, Skill.SPEECH) - 1);
    }

    private static boolean passes(ServerPlayer player, Person person, Dialogue.Check check) {
        return (check.natures().isEmpty() || person.nature() != null && check.natures().contains(person.nature()))
                && check.opinion().has(trust(player, person))
                && check.skill().map(skill -> Skills.level(player, skill) >= check.level()).orElse(true);
    }

    private static boolean sayable(ServerPlayer player, Talk talk, Dialogue.Line line) {
        return talk.hearsay.knows(line) && line.unrest().has(talk.hearsay.unrest()) && suits(player, talk.person, line);
    }

    private static boolean open(ServerPlayer player, Talk talk, Dialogue.Choice choice) {
        return choice.reputation().has(Reputation.of(player, talk.person.faction())) && choice.opinion().has(talk.person.attitude(player))
                && choice.fine().has(fine(player, talk.person))
                && (choice.settles().filter(how -> how == Dialogue.Settles.SERVES).isEmpty() || Justice.possible(player, talk.person))
                && (choice.opens().isEmpty() || talk.person.wares() != null)
                && !(choice.daily() && talk.asked.contains(choice.say()));
    }

    private static TalkS2C.Mark temper(Identifier nature) {
        return new TalkS2C.Mark(nature.withPrefix("nature/"), TalkS2C.Sign.PLAIN, Component.translatable("nature." + nature.getNamespace() + "." + nature.getPath()));
    }

    private static List<TalkS2C.Mark> marks(ServerPlayer player, Person person, Dialogue.Choice choice) {
        List<TalkS2C.Mark> marks = new ArrayList<>();
        if (choice.settles().filter(how -> how == Dialogue.Settles.PAYS).isPresent()) {
            int fine = fine(player, person);
            marks.add(new TalkS2C.Mark(Identifier.fromNamespaceAndPath(Epos.MODID, "coin"), Shop.money(player, person) >= fine ? TalkS2C.Sign.ENOUGH : TalkS2C.Sign.SHORT,
                    Component.translatable(person.outlaw() ? "dialogue.epos.check.ransom" : "dialogue.epos.check.fine", Shop.money(player, person), fine)));
        }
        choice.check().ifPresent(check -> {
            check.skill().ifPresent(skill -> {
                int level = Skills.level(player, skill);
                marks.add(new TalkS2C.Mark(Identifier.fromNamespaceAndPath(Epos.MODID, "skill/" + skill.name().toLowerCase(Locale.ROOT)),
                        level >= check.level() ? TalkS2C.Sign.ENOUGH : TalkS2C.Sign.SHORT,
                        Component.translatable("dialogue.epos.check.skill", Skills.name(skill), level, check.level())));
            });
            if (!check.opinion().equals(Dialogue.Range.ANY)) {
                marks.add(new TalkS2C.Mark(Identifier.fromNamespaceAndPath(Epos.MODID, "trust"),
                        check.opinion().has(trust(player, person)) ? TalkS2C.Sign.ENOUGH : TalkS2C.Sign.SHORT, Component.translatable("dialogue.epos.check.trust")));
            }
            check.natures().forEach(nature -> marks.add(temper(nature)));
        });
        return marks;
    }

    private static void offer(ServerPlayer player, Talk talk, String node, Component line) {
        talk.choices = Dialogue.choices(talk.nodes, node, choice -> open(player, talk, choice), one -> sayable(player, talk, one));
        talk.answered = talk.choices.isEmpty();
        send(player, talk, line, talk.answered ? TalkS2C.Stage.LAST : TalkS2C.Stage.ASKS);
    }

    private static void send(ServerPlayer player, Talk talk, Component line, TalkS2C.Stage stage) {
        List<TalkS2C.Option> options = new ArrayList<>();
        talk.choices.forEach(choice -> options.add(new TalkS2C.Option(Component.translatable(choice.say(), fine(player, talk.person)), talk.asked.contains(choice.say()), marks(player, talk.person, choice))));
        PacketDistributor.sendToPlayer(player, new TalkS2C(talk.person.getId(), line, options, stage, talk.person.nature() == null ? List.of() : List.of(temper(talk.person.nature()))));
    }

    public static void end(Person person) {
        if (with(person) instanceof ServerPlayer player) {
            end(player);
        }
    }

    private static void end(ServerPlayer player) {
        Talk talk = TALKS.remove(player.getUUID());
        if (talk != null) {
            PacketDistributor.sendToPlayer(player, new TalkS2C(talk.person.getId(), Component.empty(), List.of(), TalkS2C.Stage.OVER, List.of()));
            if (talk.person.outlaw() && Surrender.ransom(talk.person, player) > 0) {
                Surrender.broken(talk.person, player);
            }
        }
    }
}
