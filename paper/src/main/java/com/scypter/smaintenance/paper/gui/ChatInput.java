package com.scypter.smaintenance.paper.gui;

import com.scypter.smaintenance.core.message.Messages;
import com.scypter.smaintenance.paper.PaperRuntime;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class ChatInput implements Listener {
    private static final long TIMEOUT_TICKS = 60 * 20L;

    private final PaperRuntime rt;
    private final Map<UUID, Consumer<String>> waiting = new ConcurrentHashMap<UUID, Consumer<String>>();

    public ChatInput(PaperRuntime rt) {
        this.rt = rt;
    }

    public void ask(final Player p, String promptKey, final Consumer<String> answer) {
        final UUID id = p.getUniqueId();
        waiting.put(id, answer);
        rt.text.message(p, rt.messages.get(promptKey, Messages.ph()));
        rt.tasks.runLater(new Runnable() {
            public void run() {
                if (waiting.remove(id, answer)) {
                    cancelled(p);
                }
            }
        }, TIMEOUT_TICKS);
    }

    public void forget(Player p) {
        waiting.remove(p.getUniqueId());
    }

    private void cancelled(Player p) {
        rt.text.message(p, rt.messages.get("gui-input-cancelled", Messages.ph()));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent e) {
        final Player p = e.getPlayer();
        final Consumer<String> answer = waiting.remove(p.getUniqueId());
        if (answer == null) {
            return;
        }
        e.setCancelled(true);
        String text = e.getMessage().trim();
        final boolean cancel = text.isEmpty() || text.equalsIgnoreCase("cancel") || text.equalsIgnoreCase("отмена");
        if (cancel) {
            cancelled(p);
        }
        final String value = cancel ? null : text;
        rt.tasks.runEntity(p, new Runnable() {
            public void run() {
                answer.accept(value);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        forget(e.getPlayer());
    }
}
