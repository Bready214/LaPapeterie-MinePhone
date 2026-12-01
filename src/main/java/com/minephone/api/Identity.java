package com.minephone.api;

import com.minephone.server.PhoneData;
import com.minephone.server.ServerEco;
import com.minephone.server.ServerMail;
import net.minecraft.server.level.ServerPlayer;

/**
 * Création d'un personnage (appelé par « Gestionnaire de Personnage » à la première création) :
 * adresse MineMail particulière prénom.nom@minemail.fr, carte d'identité enregistrée sur Info.gouv / ANTS
 * et carte physique donnée au joueur. Côté serveur.
 */
public final class Identity {
    private Identity() {}

    /**
     * @param sex       "M", "F" ou "X"
     * @param birth     JJ/MM/AAAA
     * @param heightCm  taille en centimètres
     * @param mailPass  mot de passe choisi pour la boîte mail (vide = pas de boîte créée)
     * @return l'adresse e-mail créée (vide si aucune)
     */
    public static String createCharacter(ServerPlayer p, String firstName, String lastName, String birth, String place,
                                         String sex, int heightCm, String mailPass) {
        PhoneData d = PhoneData.get(p.server);
        ServerEco.createIdentity(p, firstName, lastName, birth, place, sex, heightCm + " cm", true);
        String email = "";
        if (mailPass != null && mailPass.length() >= 4) email = ServerMail.createPersonal(p, firstName, lastName, mailPass);
        d.setDirty();
        return email;
    }
}
