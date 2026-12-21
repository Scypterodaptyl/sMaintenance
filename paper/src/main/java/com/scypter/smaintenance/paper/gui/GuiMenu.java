package com.scypter.smaintenance.paper.gui;

import com.scypter.smaintenance.core.message.Messages;
import com.scypter.smaintenance.core.state.MaintenanceState;
import com.scypter.smaintenance.core.time.StartTime;
import com.scypter.smaintenance.core.time.TimeFormatter;
import com.scypter.smaintenance.core.time.TimeParser;
import com.scypter.smaintenance.paper.PaperRuntime;
import com.scypter.smaintenance.paper.command.UuidLookup;
import com.scypter.smaintenance.paper.gui.GuiHolder.Button;
import com.scypter.smaintenance.paper.gui.GuiHolder.Page;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class GuiMenu implements Listener {
    private static final String TOGGLE = "smaintenance.command.toggle";
    private static final String SCHEDULE = "smaintenance.command.schedule";
    private static final String WHITELIST = "smaintenance.command.whitelist";

    private static final int SIZE = 54;
    private static final int HEADS_PER_PAGE = 45;
    private static final int MAX_PRESETS = 6;
    private static final int SLOT_STATUS = 4;
    private static final int ROW_TIME = 19;
    private static final int ROW_REASON = 28;
    private static final int SLOT_TOGGLE = 47;
    private static final int SLOT_SCHEDULE = 49;
    private static final int SLOT_WHITELIST = 51;
    private static final int SLOT_PREV = 45;
    private static final int SLOT_BACK = 49;
    private static final int SLOT_ADD = 51;
    private static final int SLOT_NEXT = 53;
    private static final long TOGGLE_GUARD_MS = 1000;

    private final PaperRuntime rt;
    private final ChatInput input;
    private final Map<UUID, GuiHolder> open = new ConcurrentHashMap<UUID, GuiHolder>();
    private volatile List<String> times = new ArrayList<String>();
    private volatile List<String> reasons = new ArrayList<String>();

    public GuiMenu(PaperRuntime rt, ChatInput input) {
        this.rt = rt;
        this.input = input;
        reload();
    }

    public void reload() {
        List<String> t = new ArrayList<String>();
        for (String raw : rt.plugin.getConfig().getStringList("gui.times")) {
            try {
                TimeParser.parseMillis(raw);
                t.add(raw.trim());
            } catch (IllegalArgumentException e) {
                rt.plugin.getLogger().warning("Bad 'gui.times' entry \"" + raw + "\": " + e.getMessage());
            }
        }
        List<String> r = rt.plugin.getConfig().getStringList("gui.reasons");
        if (r.isEmpty()) {
            r = new ArrayList<String>();
            for (String part : rt.messages.plain("gui-reason-presets", "").split(";")) {
                if (!part.trim().isEmpty()) {
                    r.add(part.trim());
                }
            }
        }
        times = limit(t, "gui.times");
        reasons = limit(r, "gui.reasons");
    }

    private List<String> limit(List<String> list, String key) {
        if (list.size() <= MAX_PRESETS) {
            return list;
        }
        rt.plugin.getLogger().warning("'" + key + "' has more than " + MAX_PRESETS + " entries, the rest are not shown");
        return new ArrayList<String>(list.subList(0, MAX_PRESETS));
    }

    public static boolean canOpen(Player p) {
        return p.hasPermission(TOGGLE) || p.hasPermission(SCHEDULE) || p.hasPermission(WHITELIST);
    }

    public void open(Player p) {
        input.forget(p);
        show(p, new GuiHolder());
    }

    private void show(Player p, GuiHolder h) {
        String title = rt.text.legacyKick(rt.messages.raw("gui-title", Messages.ph()));
        if (title.length() > 32) {
            title = title.substring(0, 32);
        }
        Inventory inv = Bukkit.createInventory(h, SIZE, title);
        h.setInventory(inv);
        render(p, h);
        open.put(p.getUniqueId(), h);
        p.openInventory(inv);
    }

    public void refresh() {
        for (final Map.Entry<UUID, GuiHolder> e : open.entrySet()) {
            final Player p = rt.plugin.getServer().getPlayer(e.getKey());
            if (p == null) {
                open.remove(e.getKey(), e.getValue());
            } else if (e.getValue().page == Page.MAIN) {
                rt.tasks.runEntity(p, new Runnable() {
                    public void run() {
                        if (open.get(p.getUniqueId()) == e.getValue() && e.getValue().page == Page.MAIN) {
                            render(p, e.getValue());
                        }
                    }
                });
            }
        }
    }

    private void render(Player p, GuiHolder h) {
        h.getInventory().clear();
        h.buttons.clear();
        if (h.page == Page.WHITELIST) {
            renderWhitelist(p, h);
            return;
        }
        for (int i = 0; i < SIZE; i++) {
            if (i < 9 || i >= 45 || i % 9 == 0 || i % 9 == 8) {
                h.getInventory().setItem(i, filler());
            }
        }
        if (h.page == Page.START) {
            renderStart(p, h);
        } else {
            renderMain(p, h);
        }
    }

    private void renderMain(final Player p, final GuiHolder h) {
        final MaintenanceState s = rt.manager.snapshot();
        final boolean on = s.isEnabled();
        final Map<String, String> ph = rt.placeholders(s);
        Map<String, String> state = Messages.ph("state", rt.messages.plain(on ? "gui-state-on" : "gui-state-off", on ? "ON" : "OFF"));
        ItemStack status;
        if (on) {
            status = item(material("PAPER"), "gui-status", state, "gui-status-on-lore", ph);
        } else if (rt.manager.startsIn() > 0) {
            status = item(material("PAPER"), "gui-status", state, "gui-status-scheduled-lore", Messages.ph(
                    "time_left", TimeFormatter.format(rt.manager.startsIn()), "reason", reasonText(s.getScheduledReason())));
        } else {
            status = item(material("PAPER"), "gui-status", state, "gui-draft-lore", draft(h));
        }
        h.getInventory().setItem(SLOT_STATUS, status);

        if (on) {
            edit(p, h, ROW_TIME + 1, "gui-shorten", "10m", "gui-shorten-lore", new Runnable() {
                public void run() {
                    rt.manager.shorten(p.getName(), 600_000L);
                }
            });
            edit(p, h, ROW_TIME + 3, "gui-extend", "10m", null, add(p, 600_000L));
            edit(p, h, ROW_TIME + 5, "gui-extend", "1h", null, add(p, 3_600_000L));
        } else {
            for (int i = 0; i < times.size(); i++) {
                timeButton(p, h, ROW_TIME + i, times.get(i));
            }
            timeButton(p, h, ROW_TIME + times.size(), "");
        }

        String current = on ? (s.getReason() == null ? "" : s.getReason()) : h.reason;
        for (int i = 0; i < reasons.size(); i++) {
            final String r = reasons.get(i);
            boolean selected = r.equals(current);
            put(p, h, ROW_REASON + i, item(material(selected ? "EMERALD" : "BOOK"), "gui-reason", Messages.ph("reason", r),
                    selected ? "gui-selected-lore" : "gui-select-lore", Messages.ph()), on ? TOGGLE : null, new Runnable() {
                public void run() {
                    reason(p, h, r);
                }
            });
        }
        put(p, h, ROW_REASON + reasons.size(), item(material("NAME_TAG"), "gui-reason-custom", Messages.ph(), "gui-custom-lore", Messages.ph()),
                on ? TOGGLE : null, new Runnable() {
            public void run() {
                ask(p, h, "gui-input-reason", new Consumer<String>() {
                    public void accept(String text) {
                        if (rt.manager.isEnabled() && !p.hasPermission(TOGGLE)) {
                            return;
                        }
                        reason(p, h, text);
                    }
                });
            }
        });

        put(p, h, SLOT_TOGGLE, on
                ? item(material("REDSTONE_BLOCK"), "gui-disable", Messages.ph(), null, null)
                : item(material("EMERALD_BLOCK"), "gui-enable", Messages.ph(), "gui-draft-lore", draft(h)), TOGGLE, new Runnable() {
            public void run() {
                toggle(p, h, on);
            }
        });
        if (rt.manager.startsIn() > 0) {
            put(p, h, SLOT_SCHEDULE, item(material("BARRIER", "REDSTONE"), "gui-schedule-cancel", Messages.ph(), "gui-status-scheduled-lore", Messages.ph(
                    "time_left", TimeFormatter.format(rt.manager.startsIn()), "reason", reasonText(s.getScheduledReason()))), SCHEDULE, new Runnable() {
                public void run() {
                    rt.manager.cancelSchedule();
                }
            });
        } else if (!on) {
            put(p, h, SLOT_SCHEDULE, item(material("COMPASS"), "gui-schedule", Messages.ph(), "gui-draft-lore", draft(h)), SCHEDULE, new Runnable() {
                public void run() {
                    h.page = Page.START;
                }
            });
        }
        put(p, h, SLOT_WHITELIST, item(material("WRITABLE_BOOK", "BOOK_AND_QUILL"), "gui-whitelist",
                Messages.ph("count", String.valueOf(rt.whitelist.size())), null, null), WHITELIST, new Runnable() {
            public void run() {
                h.whitelistPage = 0;
                h.page = Page.WHITELIST;
            }
        });
    }

    private void renderStart(final Player p, final GuiHolder h) {
        h.getInventory().setItem(SLOT_STATUS, item(material("PAPER"), "gui-schedule", Messages.ph(), "gui-draft-lore", draft(h)));
        for (int i = 0; i < times.size(); i++) {
            final String t = times.get(i);
            put(p, h, ROW_TIME + i, item(clock(), "gui-schedule-in", Messages.ph("time", t), null, null), SCHEDULE, new Runnable() {
                public void run() {
                    schedule(p, h, t);
                }
            });
        }
        put(p, h, ROW_TIME + times.size(), item(material("NAME_TAG"), "gui-schedule-custom", Messages.ph(), "gui-schedule-custom-lore", Messages.ph()),
                SCHEDULE, new Runnable() {
            public void run() {
                ask(p, h, "gui-input-start", new Consumer<String>() {
                    public void accept(String text) {
                        if (p.hasPermission(SCHEDULE)) {
                            schedule(p, h, text);
                        }
                    }
                });
            }
        });
        back(p, h);
    }

    private void renderWhitelist(final Player p, final GuiHolder h) {
        List<Map.Entry<UUID, String>> all = new ArrayList<Map.Entry<UUID, String>>(rt.whitelist.entries().entrySet());
        int last = Math.max(0, (all.size() - 1) / HEADS_PER_PAGE);
        h.whitelistPage = Math.max(0, Math.min(last, h.whitelistPage));
        int from = h.whitelistPage * HEADS_PER_PAGE;
        for (int i = from; i < Math.min(all.size(), from + HEADS_PER_PAGE); i++) {
            final UUID id = all.get(i).getKey();
            String name = all.get(i).getValue() == null ? id.toString() : all.get(i).getValue();
            h.getInventory().setItem(i - from, head(name));
            h.buttons.put(i - from, new Button(WHITELIST, new Consumer<Boolean>() {
                public void accept(Boolean shift) {
                    if (shift && rt.whitelist.remove(id)) {
                        rt.saveAsync();
                    }
                }
            }));
        }
        if (h.whitelistPage > 0) {
            page(p, h, SLOT_PREV, "gui-page-prev", -1);
        }
        if (h.whitelistPage < last) {
            page(p, h, SLOT_NEXT, "gui-page-next", 1);
        }
        put(p, h, SLOT_ADD, item(material("NAME_TAG"), "gui-whitelist-add", Messages.ph(), "gui-custom-lore", Messages.ph()), WHITELIST, new Runnable() {
            public void run() {
                ask(p, h, "gui-input-player", new Consumer<String>() {
                    public void accept(String name) {
                        if (p.hasPermission(WHITELIST)) {
                            addToWhitelist(p, h, name);
                        }
                    }
                });
            }
        });
        back(p, h);
    }

    private void page(Player p, final GuiHolder h, int slot, String key, final int step) {
        put(p, h, slot, item(material("ARROW"), key, Messages.ph(), null, null), WHITELIST, new Runnable() {
            public void run() {
                h.whitelistPage += step;
            }
        });
    }

    private void back(Player p, final GuiHolder h) {
        put(p, h, SLOT_BACK, item(material("ARROW"), "gui-back", Messages.ph(), null, null), null, new Runnable() {
            public void run() {
                h.page = Page.MAIN;
            }
        });
    }

    private void timeButton(Player p, final GuiHolder h, int slot, final String time) {
        boolean selected = h.time.equals(time);
        ItemStack it = item(selected ? material("EMERALD") : clock(), time.isEmpty() ? "gui-time-none" : "gui-time", Messages.ph("time", time),
                selected ? "gui-selected-lore" : "gui-select-lore", Messages.ph());
        put(p, h, slot, it, null, new Runnable() {
            public void run() {
                h.time = time;
            }
        });
    }

    private void edit(Player p, GuiHolder h, int slot, String key, String time, String loreKey, Runnable action) {
        put(p, h, slot, item(clock(), key, Messages.ph("time", time), loreKey, Messages.ph()), TOGGLE, action);
    }

    private Runnable add(final Player p, final long millis) {
        return new Runnable() {
            public void run() {
                if (!rt.manager.extend(p.getName(), millis)) {
                    rt.manager.setTimeLeft(p.getName(), millis);
                }
            }
        };
    }

    private void reason(Player p, GuiHolder h, String text) {
        if (!rt.manager.setReason(p.getName(), text)) {
            h.reason = text;
        }
    }

    private void toggle(Player p, GuiHolder h, boolean shownOn) {
        long now = System.currentTimeMillis();
        if (now - h.toggledAt < TOGGLE_GUARD_MS || rt.manager.isEnabled() != shownOn) {
            return;
        }
        h.toggledAt = now;
        boolean done = shownOn ? rt.tryDisable(p.getName()) : rt.tryEnable(p.getName(), draftMillis(h), h.reason);
        if (!done) {
            rt.text.message(p, rt.messages.get("action-cancelled", Messages.ph()));
        }
    }

    private void schedule(Player p, GuiHolder h, String start) {
        long delay;
        try {
            delay = StartTime.parseDelay(start, System.currentTimeMillis(), rt.timeZone());
        } catch (IllegalArgumentException e) {
            rt.text.message(p, rt.messages.get("invalid-time", Messages.ph()));
            return;
        }
        rt.manager.schedule(p.getName(), delay, draftMillis(h), h.reason);
        rt.text.message(p, rt.messages.get("scheduled", Messages.ph("time_left", TimeFormatter.format(delay), "reason", reasonText(h.reason))));
        h.page = Page.MAIN;
    }

    private void addToWhitelist(final Player p, final GuiHolder h, final String name) {
        UuidLookup.resolve(rt, name, new UuidLookup.Callback() {
            public void done(final UUID id, final String exact) {
                if (id == null) {
                    rt.text.message(p, rt.messages.get("whitelist-unknown-player", Messages.ph("player", name)));
                    return;
                }
                rt.whitelist.add(id, exact);
                rt.saveAsync();
                rt.text.message(p, rt.messages.get("whitelist-added", Messages.ph("player", exact)));
                rt.tasks.runEntity(p, new Runnable() {
                    public void run() {
                        if (open.get(p.getUniqueId()) == h) {
                            render(p, h);
                        }
                    }
                });
            }
        });
    }

    private void ask(final Player p, final GuiHolder h, final String promptKey, final Consumer<String> use) {
        rt.tasks.runEntity(p, new Runnable() {
            public void run() {
                p.closeInventory();
                input.ask(p, promptKey, new Consumer<String>() {
                    public void accept(String text) {
                        if (text != null) {
                            use.accept(text);
                        }
                        if (p.isOnline() && canOpen(p)) {
                            show(p, h);
                        }
                    }
                });
            }
        });
    }

    private long draftMillis(GuiHolder h) {
        return h.time.isEmpty() ? 0 : TimeParser.parseMillis(h.time);
    }

    private Map<String, String> draft(GuiHolder h) {
        return Messages.ph("time", h.time.isEmpty() ? "-" : h.time, "reason", reasonText(h.reason));
    }

    private String reasonText(String reason) {
        return reason == null || reason.isEmpty() ? rt.plugin.getConfig().getString("default-reason", "Technical works") : reason;
    }

    private void put(Player p, GuiHolder h, int slot, ItemStack it, String node, final Runnable action) {
        if (node != null && !p.hasPermission(node)) {
            return;
        }
        h.getInventory().setItem(slot, it);
        h.buttons.put(slot, new Button(node, new Consumer<Boolean>() {
            public void accept(Boolean shift) {
                action.run();
            }
        }));
    }

    private static Material find(String... names) {
        for (String n : names) {
            try {
                return Material.valueOf(n);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return null;
    }

    private static Material material(String... names) {
        Material m = find(names);
        return m == null ? Material.STONE : m;
    }

    private static Material clock() {
        return material("CLOCK", "WATCH");
    }

    @SuppressWarnings("deprecation")
    private static ItemStack variant(String modern, String legacy, int data) {
        Material m = find(modern);
        return m != null ? new ItemStack(m, 1) : new ItemStack(material(legacy), 1, (short) data);
    }

    private static ItemStack filler() {
        ItemStack it = variant("BLACK_STAINED_GLASS_PANE", "STAINED_GLASS_PANE", 15);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(" ");
        it.setItemMeta(meta);
        return it;
    }

    @SuppressWarnings("deprecation")
    private ItemStack head(String name) {
        ItemStack it = variant("PLAYER_HEAD", "SKULL_ITEM", 3);
        ItemMeta meta = it.getItemMeta();
        if (meta instanceof SkullMeta && name.matches("[A-Za-z0-9_]{1,16}")) {
            ((SkullMeta) meta).setOwner(name);
        }
        it.setItemMeta(meta);
        return describe(it, "gui-whitelist-player", Messages.ph("player", name), "gui-whitelist-player-lore", Messages.ph());
    }

    private ItemStack item(Material m, String key, Map<String, String> ph, String loreKey, Map<String, String> lorePh) {
        return describe(new ItemStack(m, 1), key, ph, loreKey, lorePh);
    }

    private ItemStack describe(ItemStack it, String key, Map<String, String> ph, String loreKey, Map<String, String> lorePh) {
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(rt.text.legacyKick(rt.messages.raw(key, ph)));
        if (loreKey != null) {
            meta.setLore(Arrays.asList(rt.text.legacyKick(rt.messages.raw(loreKey, lorePh)).split("\n")));
        }
        it.setItemMeta(meta);
        return it;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof GuiHolder)) {
            return;
        }
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player)) {
            return;
        }
        Player p = (Player) e.getWhoClicked();
        GuiHolder h = (GuiHolder) e.getInventory().getHolder();
        Button b = h.buttons.get(e.getRawSlot());
        if (b == null) {
            return;
        }
        if (b.node == null || p.hasPermission(b.node)) {
            b.action.accept(e.isShiftClick());
        }
        render(p, h);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof GuiHolder) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory().getHolder() instanceof GuiHolder) {
            open.remove(e.getPlayer().getUniqueId(), (GuiHolder) e.getInventory().getHolder());
        }
    }
}
