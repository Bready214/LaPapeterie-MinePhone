package com.minephone.server;

import com.minephone.WorldCalendar;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Calendrier côté serveur : chargement, envoi aux joueurs, annonce du nouveau jour, commandes. */
public final class ServerCalendar {
    private static long lastDay = Long.MIN_VALUE;

    private ServerCalendar() {}

    public static void start() {
        WorldCalendar.load();
        lastDay = Long.MIN_VALUE;
    }

    public static void send(ServerPlayer p) {
        ServerPhone.send(p, "cal", WorldCalendar.toTag());
    }

    private static void sendAll(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) send(p);
    }

    public static void tick(MinecraftServer s) {
        if (s.getTickCount() % 20 != 0) return;
        long day = Math.floorDiv(s.overworld().getDayTime(), 24000);
        if (lastDay != Long.MIN_VALUE && day != lastDay && WorldCalendar.cfg.announce) {
            var d = WorldCalendar.of(day);
            String extra = d.day() == 1 ? (d.month() == 1 ? " §6— Bonne année " + d.year() + " !" : " §7— Nouveau mois") : "";
            s.getPlayerList().broadcastSystemMessage(Component.literal("§b📅 " + d.full() + extra), false);
        }
        lastDay = day;
    }

    /**
     * /time set ne remonte jamais le temps : il avance jusqu'au prochain moment demandé (ex. 18 h le lundi,
     * /time set 6000 → mardi 12 h). Le calendrier, basé sur les ticks du monde, continue donc d'avancer.
     */
    public static void onCommand(net.minecraftforge.event.CommandEvent e) {
        String in = e.getParseResults().getReader().getString().trim();
        if (in.startsWith("/")) in = in.substring(1);
        String[] a = in.split("\s+");
        if (a.length != 3 || !a[0].equalsIgnoreCase("time") || !a[1].equalsIgnoreCase("set")) return;
        CommandSourceStack src = e.getParseResults().getContext().getSource();
        if (!src.hasPermission(2)) return;
        long target;
        switch (a[2].toLowerCase()) {
            case "day" -> target = 1000;
            case "noon" -> target = 6000;
            case "night" -> target = 13000;
            case "midnight" -> target = 18000;
            default -> {
                String v = a[2].toLowerCase();
                long mul = 1;
                if (v.endsWith("d")) {
                    mul = 24000;
                    v = v.substring(0, v.length() - 1);
                } else if (v.endsWith("s")) {
                    mul = 20;
                    v = v.substring(0, v.length() - 1);
                } else if (v.endsWith("t")) v = v.substring(0, v.length() - 1);
                try {
                    target = (long) (Double.parseDouble(v) * mul);
                } catch (NumberFormatException ex) {
                    return;
                }
            }
        }
        e.setCanceled(true);
        MinecraftServer s = src.getServer();
        long tod = Math.floorMod(target, 24000);
        for (var lv : s.getAllLevels()) {
            long cur = lv.getDayTime();
            long delta = Math.floorMod(tod - cur, 24000);
            lv.setDayTime(cur + delta);
        }
        long now = s.overworld().getDayTime();
        long dt = Math.floorMod(now + 6000, 24000);
        String msg = String.format("Heure réglée : %s, %02d:%02d", WorldCalendar.ofTime(now).full(), dt / 1000, dt % 1000 * 60 / 1000);
        src.sendSuccess(() -> Component.literal(msg), true);
    }

    public static void register(CommandDispatcher<CommandSourceStack> disp) {
        disp.register(Commands.literal("date").executes(c -> {
            var d = WorldCalendar.ofTime(c.getSource().getServer().overworld().getDayTime());
            c.getSource().sendSuccess(() -> Component.literal("§b📅 " + d.full()), false);
            return 1;
        }));
    }

    /** Sous-commandes de /minephone : date set &lt;jour&gt; &lt;mois&gt; &lt;année&gt; et date reload. */
    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> adminNode() {
        return Commands.literal("date")
                .then(Commands.literal("reload").executes(c -> {
                    WorldCalendar.load();
                    sendAll(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("Calendrier rechargé : "
                            + WorldCalendar.ofTime(c.getSource().getServer().overworld().getDayTime()).full()), true);
                    return 1;
                }))
                .then(Commands.literal("set")
                        .then(Commands.argument("jour", IntegerArgumentType.integer(1))
                                .then(Commands.argument("mois", IntegerArgumentType.integer(1))
                                        .then(Commands.argument("annee", IntegerArgumentType.integer())
                                                .executes(c -> {
                                                    int dd = IntegerArgumentType.getInteger(c, "jour"), mm = IntegerArgumentType.getInteger(c, "mois"),
                                                            yy = IntegerArgumentType.getInteger(c, "annee");
                                                    if (dd > WorldCalendar.cfg.daysPerMonth || mm > WorldCalendar.cfg.monthsPerYear) {
                                                        c.getSource().sendFailure(Component.literal("Date invalide"));
                                                        return 0;
                                                    }
                                                    MinecraftServer s = c.getSource().getServer();
                                                    long now = Math.floorDiv(s.overworld().getDayTime(), 24000);
                                                    WorldCalendar.cfg.offsetDays = WorldCalendar.dayIndexOf(dd, mm, yy) - now;
                                                    WorldCalendar.save();
                                                    sendAll(s);
                                                    c.getSource().sendSuccess(() -> Component.literal("Nous sommes le " + WorldCalendar.of(now).full()), true);
                                                    return 1;
                                                })))));
    }
}
