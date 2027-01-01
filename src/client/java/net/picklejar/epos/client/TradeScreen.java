package net.picklejar.epos.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.network.TradeC2S;
import net.picklejar.epos.network.TradeS2C;
import net.picklejar.epos.trade.Haggle;
import org.lwjgl.glfw.GLFW;

public final class TradeScreen extends Screen {
    private static final int HEIGHT = 212;
    private static final int MARGIN = 12;
    private static final int CELL = 20;
    private static final int MOST_COLUMNS = 6;
    private static final int LEAST_COLUMNS = 4;
    private static final int GAP = 16;
    private static final int ROWS = 6;
    private static final int DEAL_COLUMNS = 5;
    private static final int DEAL_ROWS = 2;
    private static final int TENTHS = 10;
    private static final int BUTTON = 15;
    private static final int TOO_LITTLE = 0xFF9C2F22;

    private static final int PANEL_W = 236;
    private static final int PANEL_H = 118;
    private static final int BAR_H = 8;
    private static final int MOODS = 4;
    private static final int[] TEMPER = {0xFF6E9B45, 0xFFC9A23A, 0xFFC9702E, 0xFFA8321F};

    private final Side mine = new Side();
    private final Side theirs = new Side();
    private TradeS2C state;
    private int stands;
    private int offer;
    private boolean answered;
    private boolean haggling;
    private boolean dragging;
    private int columns = MOST_COLUMNS;
    private int wide;
    private int left;
    private int top;

    private static final class Side {
        private List<TradeS2C.Good> goods = List.of();
        private final Map<Integer, Integer> picked = new TreeMap<>();
        private int scroll;

        private int tenths() {
            return picked.entrySet().stream().mapToInt(entry -> goods.get(entry.getKey()).tenths() * entry.getValue()).sum();
        }

        private void move(int index, int by) {
            int now = Math.clamp(picked.getOrDefault(index, 0) + by, 0, goods.get(index).tenths() > 0 ? goods.get(index).most() : 0);
            if (now == 0) {
                picked.remove(index);
            } else {
                picked.put(index, now);
            }
        }

        private List<TradeC2S.Pick> picks() {
            return picked.entrySet().stream().map(entry -> new TradeC2S.Pick(entry.getKey(), entry.getValue())).toList();
        }
    }

    private record Spot(Side side, int index, boolean inDeal) {
    }

    private TradeScreen(TradeS2C state) {
        super(Component.translatable("trade.epos.title"));
        take(state);
    }

    public static void receive(TradeS2C packet) {
        TalkView.afterOwnWords(() -> lay(packet));
    }

    private static void lay(TradeS2C packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TradeScreen screen && screen.state.person() == packet.person()) {
            screen.take(packet);
        } else if (mc.screen == null && TalkView.with(packet.person())) {
            mc.setScreen(new TradeScreen(packet));
        }
    }

    private void take(TradeS2C packet) {
        state = packet;
        mine.goods = packet.belongings();
        theirs.goods = packet.goods();
        answered = true;
        if (packet.fresh()) {
            mine.picked.clear();
            theirs.picked.clear();
            count();
            haggling = false;
        } else {
            stands = packet.asked();
            haggling &= packet.patience() > 0;
            offer = haggling ? Math.min(offer, stands) : stands;
        }
    }

    private int price() {
        return Math.ceilDiv(theirs.tenths(), TENTHS) - mine.tenths() / TENTHS;
    }

    private void count() {
        stands = price();
        offer = stands;
    }

    @Override
    protected void init() {
        int fixed = 2 * MARGIN + DEAL_COLUMNS * CELL;
        columns = Math.clamp((width - 2 * MARGIN - fixed - GAP) / (2 * CELL), LEAST_COLUMNS, MOST_COLUMNS);
        wide = Math.min(width - 2 * MARGIN, fixed + 2 * columns * CELL + 2 * GAP);
        left = (width - wide) / 2;
        top = (height - HEIGHT) / 2;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0x60000000);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int gridTop() {
        return top + MARGIN + 30;
    }

    private int theirLeft() {
        return left + wide - MARGIN - columns * CELL;
    }

    private int dealLeft() {
        return left + (wide - DEAL_COLUMNS * CELL) / 2;
    }

    private int dealTop(Side side) {
        return gridTop() + (side == theirs ? 0 : DEAL_ROWS * CELL + 14);
    }

    private int priceTop() {
        return top + HEIGHT - MARGIN - 48;
    }

    private static int cell(double x, double y, int left, int top, int columns, int rows) {
        int column = (int) Math.floor((x - left) / CELL);
        int row = (int) Math.floor((y - top) / CELL);
        return column >= 0 && column < columns && row >= 0 && row < rows ? row * columns + column : -1;
    }

    private Spot spot(double x, double y) {
        for (Side side : List.of(mine, theirs)) {
            int at = cell(x, y, side == mine ? left + MARGIN : theirLeft(), gridTop(), columns, ROWS);
            if (at >= 0 && at + side.scroll * columns < side.goods.size()) {
                return new Spot(side, at + side.scroll * columns, false);
            }
            int chosen = cell(x, y, dealLeft(), dealTop(side), DEAL_COLUMNS, DEAL_ROWS);
            if (chosen >= 0 && chosen < side.picked.size()) {
                return new Spot(side, new ArrayList<>(side.picked.keySet()).get(chosen), true);
            }
        }
        return null;
    }

    private boolean over(double x, double y, int from, int to, int line) {
        return x >= from && x < to && y >= line && y < line + BUTTON;
    }

    private boolean overDeal(double x, double y) {
        return over(x, y, dealLeft(), dealLeft() + DEAL_COLUMNS * CELL, priceTop() + 15);
    }

    private boolean overHaggle(double x, double y) {
        return over(x, y, dealLeft(), dealLeft() + DEAL_COLUMNS * CELL, priceTop() + 33);
    }

    private int panelLeft() {
        return (width - PANEL_W) / 2;
    }

    private int panelTop() {
        return (height - PANEL_H) / 2;
    }

    private int barLeft() {
        return panelLeft() + 22;
    }

    private int barRight() {
        return panelLeft() + PANEL_W - 22;
    }

    private int barTop() {
        return panelTop() + 44;
    }

    private boolean overPropose(double x, double y) {
        return over(x, y, barLeft(), width / 2 - 3, panelTop() + PANEL_H - 22);
    }

    private boolean overTake(double x, double y) {
        return over(x, y, width / 2 + 3, barRight(), panelTop() + PANEL_H - 22);
    }

    private int reach() {
        return Haggle.reach(Math.ceilDiv(theirs.tenths(), TENTHS) + mine.tenths() / TENTHS);
    }

    private int at(int price) {
        return barLeft() + Math.round((barRight() - barLeft()) * (price - price() + reach()) / (2F * reach()));
    }

    private void slide(double x) {
        offer(price() - reach() + (int) Math.round((x - barLeft()) * 2 * reach() / (barRight() - barLeft())));
    }

    private void offer(int price) {
        offer = Math.clamp(price, price() - reach(), price() + reach());
    }

    private boolean nothing() {
        return mine.picked.isEmpty() && theirs.picked.isEmpty();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        PaperUi.sheet(graphics, "trade", left, top, left + wide, top + HEIGHT);
        Person person = minecraft.level != null && minecraft.level.getEntity(state.person()) instanceof Person one ? one : null;
        Component name = person == null ? title : person.getName();
        Spot spot = haggling ? null : spot(mouseX, mouseY);
        side(graphics, mine, Component.translatable("trade.epos.yours"), state.money() - Math.max(0, offer) < 0, state.money(), left + MARGIN, spot);
        side(graphics, theirs, name, state.purse() + Math.min(0, offer) < 0, state.purse(), theirLeft(), spot);
        deal(graphics, theirs, "trade.epos.takes", spot);
        deal(graphics, mine, "trade.epos.gives", spot);
        price(graphics, mouseX, mouseY);
        int y = gridTop() + ROWS * CELL + 5;
        for (FormattedCharSequence one : font.split(state.line(), columns * CELL).stream().limit(4).toList()) {
            graphics.text(font, one, theirLeft(), y, PaperUi.ink(), false);
            y += 10;
        }
        if (haggling) {
            haggle(graphics, name, mouseX, mouseY);
        } else if (spot != null) {
            tooltip(graphics, spot, mouseX, mouseY);
        }
    }

    private void side(GuiGraphicsExtractor graphics, Side side, Component name, boolean short_, int coins, int x, Spot spot) {
        int end = x + columns * CELL;
        PaperUi.heading(graphics, font, name.getString(), (x + end) / 2, top + MARGIN, x, end);
        Component purse = Component.translatable("trade.epos.purse", coins);
        graphics.text(font, purse, (x + end - font.width(purse)) / 2, top + MARGIN + 14, short_ ? TOO_LITTLE : PaperUi.ink(), false);
        for (int i = 0; i < columns * ROWS; i++) {
            int index = i + side.scroll * columns;
            int cellX = x + i % columns * CELL;
            int cellY = gridTop() + i / columns * CELL;
            boolean filled = index < side.goods.size();
            frame(graphics, cellX, cellY, filled && spot != null && !spot.inDeal() && spot.side() == side && spot.index() == index);
            if (filled) {
                TradeS2C.Good good = side.goods.get(index);
                int rest = good.most() - side.picked.getOrDefault(index, 0);
                item(graphics, good.stack(), rest, cellX, cellY);
                if (good.tenths() == 0 || rest <= 0) {
                    graphics.fill(cellX + 1, cellY + 1, cellX + CELL - 1, cellY + CELL - 1, 0xB0DCCDA8);
                }
            }
        }
        int rows = Math.ceilDiv(side.goods.size(), columns);
        if (rows > ROWS) {
            int room = ROWS * CELL;
            int tall = room * ROWS / rows;
            int at = gridTop() + (room - tall) * side.scroll / (rows - ROWS);
            graphics.fill(end + 1, at, end + 3, at + tall, PaperUi.faded(0x90));
        }
    }

    private void frame(GuiGraphicsExtractor graphics, int x, int y, boolean over) {
        graphics.fill(x, y, x + CELL - 1, y + CELL - 1, PaperUi.faded(over ? 0x40 : 0x14));
        graphics.outline(x, y, CELL - 1, CELL - 1, over ? PaperUi.accent() : PaperUi.faded(0x50));
    }

    private void item(GuiGraphicsExtractor graphics, ItemStack stack, int count, int x, int y) {
        ItemStack shown = stack.copyWithCount(Math.max(1, count));
        graphics.item(shown, x + 1, y + 1);
        graphics.itemDecorations(font, shown, x + 1, y + 1);
    }

    private void deal(GuiGraphicsExtractor graphics, Side side, String heading, Spot spot) {
        int y = dealTop(side);
        Component words = Component.translatable(heading);
        graphics.text(font, words, left + (wide - font.width(words)) / 2, y - 11, PaperUi.accent(), false);
        List<Map.Entry<Integer, Integer>> picked = List.copyOf(side.picked.entrySet());
        for (int i = 0; i < DEAL_COLUMNS * DEAL_ROWS; i++) {
            int x = dealLeft() + i % DEAL_COLUMNS * CELL;
            int cellY = y + i / DEAL_COLUMNS * CELL;
            boolean filled = i < picked.size();
            frame(graphics, x, cellY, filled && spot != null && spot.inDeal() && spot.side() == side && spot.index() == picked.get(i).getKey());
            if (filled) {
                item(graphics, side.goods.get(picked.get(i).getKey()).stack(), picked.get(i).getValue(), x, cellY);
            }
        }
    }

    private void price(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int y = priceTop();
        int from = dealLeft();
        int to = from + DEAL_COLUMNS * CELL;
        Component asks = nothing() ? Component.translatable("trade.epos.pick") : asks();
        graphics.text(font, asks, (from + to - font.width(asks)) / 2, y + 2, PaperUi.ink(), false);
        boolean works = !nothing() && answered && !haggling;
        button(graphics, Component.translatable("trade.epos.agree").getString(), from, to, y + 15, overDeal(mouseX, mouseY), works);
        button(graphics, Component.translatable("trade.epos.haggle").getString(), from, to, y + 33, overHaggle(mouseX, mouseY), works && state.patience() > 0);
    }

    private Component asks() {
        return Component.translatable(stands >= 0 ? "trade.epos.asks" : "trade.epos.offers", Math.abs(stands));
    }

    private void haggle(GuiGraphicsExtractor graphics, Component name, int mouseX, int mouseY) {
        int x = panelLeft();
        int y = panelTop();
        graphics.fill(0, 0, width, height, 0x70000000);
        PaperUi.note(graphics, x, y, x + PANEL_W, y + PANEL_H);
        List<FormattedCharSequence> words = font.split(state.line(), PANEL_W - 16);
        graphics.text(font, words.getFirst(), (width - font.width(words.getFirst())) / 2, y + 6, PaperUi.ink(), false);

        int from = barLeft();
        int to = barRight();
        int bar = barTop();
        graphics.fill(from - 1, bar - 1, to + 1, bar + BAR_H + 1, PaperUi.ink());
        graphics.fill(from, bar, to, bar + BAR_H, 0xFFCDB98E);
        graphics.fill(Math.min(at(offer), at(stands)), bar, Math.max(at(offer), at(stands)), bar + BAR_H, 0xFFD9A441);
        graphics.fill(at(price()), bar - 3, at(price()) + 1, bar + BAR_H + 3, PaperUi.ink());

        int theirsAt = at(stands);
        for (int i = 0; i < 5; i++) {
            graphics.fill(theirsAt - 4 + i, bar - 8 + i, theirsAt + 5 - i, bar - 7 + i, PaperUi.accent());
        }
        Component asks = Component.empty().append(name).append(": ").append(Integer.toString(Math.abs(stands)));
        int asksAt = Math.clamp(theirsAt - font.width(asks) / 2, x + 6, x + PANEL_W - 6 - font.width(asks));
        graphics.text(font, asks, asksAt, bar - 19, PaperUi.accent(), false);

        int mineAt = at(offer);
        boolean over = dragging || mouseX >= from && mouseX < to && mouseY >= bar - 2 && mouseY < bar + BAR_H + 4;
        graphics.fill(mineAt - 3, bar - 3, mineAt + 4, bar + BAR_H + 3, PaperUi.ink());
        graphics.fill(mineAt - 2, bar - 2, mineAt + 3, bar + BAR_H + 2, over ? 0xFFFFE9B0 : 0xFFF0C24A);
        Component own = Component.translatable(offer >= 0 ? "trade.epos.your_price" : "trade.epos.your_want", Math.abs(offer));
        int ownAt = Math.clamp(mineAt - font.width(own) / 2, x + 6, x + PANEL_W - 6 - font.width(own));
        graphics.text(font, own, ownAt, bar + BAR_H + 6, offer > state.money() ? TOO_LITTLE : PaperUi.ink(), false);

        int mood = Math.clamp((Haggle.CALM - state.patience()) * MOODS / Haggle.CALM, 0, MOODS - 1);
        int patience = bar + BAR_H + 20;
        TalkView.icon(graphics, Identifier.fromNamespaceAndPath(Epos.MODID, "mood/" + mood), from - 1, patience, -1);
        int start = from + TalkView.MARK + 4;
        graphics.fill(start - 1, patience + 2, to + 1, patience + 10, PaperUi.ink());
        graphics.fill(start, patience + 3, to, patience + 9, 0xFFCDB98E);
        graphics.fill(start, patience + 3, start + (to - start) * state.patience() / Haggle.CALM, patience + 9, TEMPER[mood]);

        int buttons = y + PANEL_H - 22;
        button(graphics, Component.translatable("trade.epos.propose").getString(), from, width / 2 - 3, buttons, overPropose(mouseX, mouseY), answered);
        button(graphics, Component.translatable("trade.epos.take", Math.abs(stands)).getString(), width / 2 + 3, to, buttons, overTake(mouseX, mouseY), answered);
    }

    private void button(GuiGraphicsExtractor graphics, String words, int from, int to, int y, boolean over, boolean works) {
        graphics.fill(from, y, to, y + BUTTON, PaperUi.faded(over && works ? 0x40 : 0x18));
        graphics.outline(from, y, to - from, BUTTON, over && works ? PaperUi.accent() : PaperUi.faded(0x70));
        graphics.text(font, words, (from + to - font.width(words)) / 2 + 1, y + 4, works ? over ? PaperUi.accent() : PaperUi.ink() : PaperUi.faded(0x60), false);
    }

    private void tooltip(GuiGraphicsExtractor graphics, Spot spot, int mouseX, int mouseY) {
        TradeS2C.Good good = spot.side().goods.get(spot.index());
        List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, good.stack()));
        lines.add(good.tenths() == 0 ? Component.translatable("trade.epos.unwanted").withStyle(net.minecraft.ChatFormatting.GRAY)
                : Component.translatable("trade.epos.each", number(good.tenths())).withStyle(net.minecraft.ChatFormatting.GOLD));
        graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }

    private static String number(int tenths) {
        return tenths % TENTHS == 0 ? Integer.toString(tenths / TENTHS) : String.format(java.util.Locale.ROOT, "%.1f", tenths / (float) TENTHS);
    }

    private void start() {
        haggling = true;
        offer = stands;
    }

    private void send(boolean leaves) {
        answered = false;
        ClientPacketDistributor.sendToServer(new TradeC2S(state.person(), leaves ? List.of() : theirs.picks(), leaves ? List.of() : mine.picks(), offer, leaves));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (haggling) {
            if (overPropose(event.x(), event.y()) && answered) {
                send(false);
            } else if (overTake(event.x(), event.y()) && answered) {
                offer = stands;
                send(false);
            } else if (event.x() >= barLeft() - 4 && event.x() < barRight() + 4 && event.y() >= barTop() - 8 && event.y() < barTop() + BAR_H + 6) {
                dragging = true;
                slide(event.x());
            }
            return true;
        }
        Spot spot = spot(event.x(), event.y());
        if (spot != null) {
            boolean back = spot.inDeal() || event.button() == 1;
            int many = event.hasShiftDown() ? spot.side().goods.get(spot.index()).stack().getMaxStackSize() : 1;
            if (back || spot.side().picked.containsKey(spot.index()) || spot.side().picked.size() < DEAL_COLUMNS * DEAL_ROWS) {
                spot.side().move(spot.index(), back ? -many : many);
                count();
            }
            return true;
        }
        if (!nothing() && answered && overDeal(event.x(), event.y())) {
            send(false);
            return true;
        }
        if (!nothing() && answered && state.patience() > 0 && overHaggle(event.x(), event.y())) {
            start();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (dragging) {
            slide(event.x());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int by = (int) Math.signum(scrollY);
        if (haggling) {
            offer(offer + by);
            return true;
        }
        Side side = mouseX < width / 2.0 ? mine : theirs;
        side.scroll = Math.clamp(side.scroll - by, 0, Math.max(0, Math.ceilDiv(side.goods.size(), columns) - ROWS));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ENTER && !nothing() && answered) {
            send(false);
            return true;
        }
        if (haggling) {
            if (event.key() == GLFW.GLFW_KEY_LEFT || event.key() == GLFW.GLFW_KEY_RIGHT) {
                offer(offer + (event.key() == GLFW.GLFW_KEY_LEFT ? -1 : 1));
            } else if (event.key() == GLFW.GLFW_KEY_ESCAPE || minecraft.options.keyInventory.matches(event)) {
                haggling = false;
                offer = stands;
            }
            return true;
        }
        if (minecraft.options.keyInventory.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void tick() {
        if (!TalkView.with(state.person())) {
            minecraft.setScreen(null);
        }
    }

    @Override
    public void onClose() {
        send(true);
        minecraft.setScreen(null);
        TalkView.resume();
    }
}
