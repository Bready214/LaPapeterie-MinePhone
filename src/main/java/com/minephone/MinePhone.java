package com.minephone;

import com.minephone.item.PhoneItem;
import com.minephone.item.SimCardItem;
import com.minephone.network.Net;
import com.minephone.server.CallManager;
import com.minephone.server.ServerPhone;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

@Mod(MinePhone.MODID)
public class MinePhone {
    public static final String MODID = "minephone";
    public static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    /** Coloris de l'iPhone : identifiant, nom affiché, couleur (pour l'OS). */
    public static final String[][] COLORS = {
            {"bordeaux", "Bordeaux", "6E2A33"},
            {"noir", "Titane noir", "2B2C30"},
            {"argent", "Titane naturel", "B9B4AA"},
            {"bleu", "Bleu océan", "2F4A66"},
            {"rose", "Rose", "E7B8BE"},
    };

    public static final List<RegistryObject<Item>> PHONES = new ArrayList<>();
    static {
        for (String[] c : COLORS) {
            int color = Integer.parseInt(c[2], 16);
            PHONES.add(ITEMS.register("iphone_" + c[0], () -> new PhoneItem(new Item.Properties().stacksTo(1), c[1], color)));
        }
    }

    public static final RegistryObject<Item> SIM = ITEMS.register("sim_card", () -> new SimCardItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.literal("MinePhone"))
            .icon(() -> new ItemStack(PHONES.get(0).get()))
            .displayItems((p, out) -> {
                for (var ph : PHONES) out.accept(ph.get());
                out.accept(SIM.get());
            }).build());

    public MinePhone() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        TABS.register(bus);
        bus.addListener(this::setup);
        MinecraftForge.EVENT_BUS.addListener(this::serverTick);
        MinecraftForge.EVENT_BUS.addListener(this::logout);
    }

    private void setup(FMLCommonSetupEvent e) {
        e.enqueueWork(Net::register);
    }

    private void serverTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) CallManager.tick(e.getServer());
    }

    private void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        CallManager.playerLeft(e.getEntity().getUUID(), e.getEntity().getServer());
        ServerPhone.playerLeft(e.getEntity().getUUID());
    }
}
