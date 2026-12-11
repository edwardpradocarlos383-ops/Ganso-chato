package com.ganso;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public class GansoMod implements ModInitializer {
    public static EntityType<Ganso> GANSO;
    public static SoundEvent QUACK;
    public static SoundEvent COMER;
    public static SoundEvent CREEPER;

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("ganso", path);
    }

    private static SoundEvent som(String nome) {
        Identifier id = id(nome);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    @Override
    public void onInitialize() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id("ganso"));
        GANSO = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                EntityType.Builder.of(Ganso::new, MobCategory.MISC)
                        .sized(0.6F, 1.1F)
                        .eyeHeight(1.0F)
                        .passengerAttachments(0.7F)
                        .build(key));
        FabricDefaultAttributeRegistry.register(GANSO, Ganso.atributos());
        QUACK = som("quack");
        COMER = som("comer");
        CREEPER = som("creeper");

        CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> Comandos.registrar(dispatcher));

        // O ganso segue o dono quando ele muda de dimensão. Não adianta fugir.
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origem, destino) -> {
            for (Ganso g : origem.getEntities(GANSO, g -> g.ehDono(player))) {
                g.seguirAte(player);
            }
        });
    }
}
