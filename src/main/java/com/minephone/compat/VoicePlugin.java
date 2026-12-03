package com.minephone.compat;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;

/** Greffon Simple Voice Chat : chargé par Voice Chat seulement s'il est installé. */
@ForgeVoicechatPlugin
public class VoicePlugin implements VoicechatPlugin {
    static volatile VoicechatServerApi api;

    @Override
    public String getPluginId() {
        return "minephone";
    }

    @Override
    public void registerEvents(EventRegistration r) {
        r.registerEvent(VoicechatServerStartedEvent.class, e -> api = e.getVoicechat());
        // Enregistrement vidéo : on garde ce que le joueur dit et entend dans Voice Chat.
        r.registerEvent(de.maxhenkel.voicechat.api.events.ClientSoundEvent.class, e -> VoiceRec.own(e.getRawAudio()));
        r.registerEvent(de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent.EntitySound.class,
                e -> VoiceRec.entity(e.getId(), e.getRawAudio(), e.getDistance()));
        r.registerEvent(de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent.LocationalSound.class,
                e -> VoiceRec.located(e.getId(), e.getRawAudio(), e.getPosition().getX(), e.getPosition().getY(), e.getPosition().getZ(), e.getDistance()));
        r.registerEvent(de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent.StaticSound.class,
                e -> VoiceRec.located(e.getId(), e.getRawAudio(), Double.NaN, 0, 0, 0));
    }
}
