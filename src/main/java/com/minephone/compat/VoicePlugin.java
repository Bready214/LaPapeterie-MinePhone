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
    }
}
