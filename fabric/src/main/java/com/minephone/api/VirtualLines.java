package com.minephone.api;

import com.minephone.item.PhoneItem;
import com.minephone.server.CallManager;
import com.minephone.server.PhoneData;
import com.minephone.server.ServerPhone;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Lignes "virtuelles" : des numeros tenus par un autre mod (ex. des PNJ) au lieu d'un joueur.
 * Un mod enregistre un {@link Handler} ; MinePhone lui transmet SMS, appels et voix destines a ces numeros.
 */
public final class VirtualLines {
    public interface Handler {
        /** Un joueur a envoye un SMS a la ligne virtuelle {@code virt}. */
        void onMessage(MinecraftServer s, String virt, String fromNum, String text);
        /** Un joueur appelle la ligne virtuelle (ca sonne) : appeler {@link #answer} ou {@link #hangup}. */
        void onCall(MinecraftServer s, String virt, String fromNum, ServerPlayer caller);
        /** L'appel est decroche (dans un sens ou dans l'autre). */
        void onCallActive(MinecraftServer s, String virt, String playerNum, ServerPlayer player);
        /** Voix du joueur pendant l'appel : PCM 16 kHz mono. */
        void onVoice(MinecraftServer s, String virt, ServerPlayer player, short[] pcm, int n);
        /** Fin de l'appel ({@code status} : ok, missed, declined, busy). */
        void onCallEnd(MinecraftServer s, String virt, String playerNum, String status);
    }

    private static Handler handler;

    public static void register(Handler h) { handler = h; }

    public static Handler handler() { return handler; }

    /** Cree une nouvelle ligne virtuelle au nom de {@code name} et renvoie son numero. */
    public static String create(MinecraftServer s, String name) {
        PhoneData d = PhoneData.get(s);
        String num = d.newSim().getString("num");
        CompoundTag sim = d.sim(num);
        sim.putBoolean("virt", true);
        sim.putString("name", name);
        d.setDirty();
        return num;
    }

    public static boolean isVirtual(MinecraftServer s, String num) {
        CompoundTag sim = PhoneData.get(s).sim(num);
        return sim != null && sim.getBoolean("virt");
    }

    public static void rename(MinecraftServer s, String num, String name) {
        CompoundTag sim = PhoneData.get(s).sim(num);
        if (sim != null) { sim.putString("name", name); PhoneData.get(s).setDirty(); }
    }

    /** Numero du telephone que ce joueur porte (premier trouve avec une SIM), ou "". */
    public static String numberOf(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            String n = PhoneItem.number(st);
            if (!n.isEmpty()) return n;
        }
        return "";
    }

    /** Ajoute (ou renomme) un contact dans le repertoire de la ligne {@code owner}. */
    public static void addContact(MinecraftServer s, String owner, String num, String name) {
        PhoneData d = PhoneData.get(s);
        d.contactsOf(owner).putString(num, name.length() > 32 ? name.substring(0, 32) : name);
        d.setDirty();
        for (ServerPlayer o : ServerPhone.owners(s, owner)) ServerPhone.sync(o, owner);
    }

    /**
     * La ligne virtuelle envoie une liste d'objets avec icones (type "items").
     * Format : une ligne par categorie, "Categorie\tid*quantite|id*quantite|#texte libre".
     */
    public static void sendItems(MinecraftServer s, String virt, String to, String data) {
        CompoundTag m = PhoneData.get(s).addMsg(virt, to, "items", data.length() > 8000 ? data.substring(0, 8000) : data, 0);
        CompoundTag r = new CompoundTag();
        r.put("m", m);
        r.putString("a", "msg");
        for (ServerPlayer o : ServerPhone.owners(s, to)) com.minephone.network.Net.toPlayer(o, r.copy());
    }

    /** La ligne virtuelle envoie un SMS. */
    public static void sendMessage(MinecraftServer s, String virt, String to, String text) {
        CompoundTag m = PhoneData.get(s).addMsg(virt, to, "text", text.length() > 512 ? text.substring(0, 512) : text, 0);
        CompoundTag r = new CompoundTag();
        r.put("m", m);
        r.putString("a", "msg");
        for (ServerPlayer o : ServerPhone.owners(s, to)) com.minephone.network.Net.toPlayer(o, r.copy());
    }

    /** Affiche « ... est en train d'ecrire » chez le destinataire. */
    public static void typing(MinecraftServer s, String virt, String to) {
        CompoundTag r = new CompoundTag();
        r.putString("a", "typing");
        r.putString("from", virt);
        r.putString("app", "messages");
        for (ServerPlayer o : ServerPhone.owners(s, to)) com.minephone.network.Net.toPlayer(o, r.copy());
    }

    /** La ligne virtuelle appelle un joueur. Renvoie false si injoignable / occupe. */
    public static boolean call(MinecraftServer s, String virt, String to) { return CallManager.startVirtual(s, virt, to); }

    /** La ligne virtuelle decroche un appel entrant. */
    public static void answer(MinecraftServer s, String virt) { CallManager.answerVirtual(s, virt); }

    public static void hangup(MinecraftServer s, String virt) { CallManager.hangupNumber(s, virt); }

    public static boolean inCall(String virt) { return CallManager.inCall(virt); }

    // ------------------------------------------------------------ fiche entreprise (contacts)

    /** Fiche affichee sous le contact : cles libres (ex. "Colonie", "Metier", "Grade"), ordre conserve. */
    public static void setCard(MinecraftServer s, String num, java.util.LinkedHashMap<String, String> fields) {
        CompoundTag sim = PhoneData.get(s).sim(num);
        if (sim == null) return;
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        for (var e : fields.entrySet()) {
            if (e.getValue() == null || e.getValue().isEmpty()) continue;
            CompoundTag c = new CompoundTag();
            c.putString("k", e.getKey());
            c.putString("v", e.getValue());
            l.add(c);
        }
        CompoundTag card = new CompoundTag();
        card.put("f", l);
        if (card.equals(sim.getCompound("card"))) return;
        sim.put("card", card);
        PhoneData.get(s).setDirty();
    }

    // ------------------------------------------------------------ MineGram

    public static void gramProfile(MinecraftServer s, String virt, String name, String bio) { com.minephone.server.ServerGram.profile(s, virt, name, bio); }

    /** Publie (grande icone d'objet + legende) ; renvoie l'id de la publication. */
    public static long gramPost(MinecraftServer s, String virt, String name, String item, String caption) { return com.minephone.server.ServerGram.post(s, virt, name, item, caption); }

    public static void gramLike(MinecraftServer s, String virt, String name, long post) { com.minephone.server.ServerGram.like(s, virt, name, post); }

    public static void gramComment(MinecraftServer s, String virt, String name, long post, String text) { com.minephone.server.ServerGram.comment(s, virt, name, post, text); }

    public static void gramFollow(MinecraftServer s, String virt, String name, String who) { com.minephone.server.ServerGram.follow(s, virt, name, who); }

    /** Dernieres publications (copies) : id, f (auteur), name, cap, likes, com. */
    public static java.util.List<CompoundTag> gramRecent(MinecraftServer s, int n) { return com.minephone.server.ServerGram.recent(s, n); }

    private VirtualLines() {}
}
