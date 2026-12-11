package com.ganso;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class Travessuras {
    private static final EquipmentSlot[] ARMADURA = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    public static void cegar(ServerPlayer p, int ticks) {
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0, false, false));
    }

    /** Sorteia travessuras até uma delas ser possível na situação atual. */
    public static void aprontar(Ganso g, ServerLevel level, ServerPlayer p) {
        RandomSource r = g.getRandom();
        for (int tentativa = 0; tentativa < 12; tentativa++) {
            if (tentar(r.nextInt(15), g, level, p)) {
                return;
            }
        }
        Ganso.empurrar(p, 0.8);
        g.quack();
    }

    private static boolean tentar(int qual, Ganso g, ServerLevel level, ServerPlayer p) {
        RandomSource r = g.getRandom();
        Inventory inv = p.getInventory();
        switch (qual) {
            case 0 -> { // roubar item qualquer
                List<Integer> cheios = new ArrayList<>();
                for (int i = 0; i < 36; i++) {
                    if (!inv.getItem(i).isEmpty()) cheios.add(i);
                }
                if (cheios.isEmpty() || !g.roubar(p, cheios.get(r.nextInt(cheios.size())))) return false;
                g.falar("Achado não é roubado");
            }
            case 1 -> { // roubar armadura
                List<EquipmentSlot> vestidas = new ArrayList<>();
                for (EquipmentSlot s : ARMADURA) {
                    if (!p.getItemBySlot(s).isEmpty()) vestidas.add(s);
                }
                if (vestidas.isEmpty() || !g.bicoLivre()) return false;
                EquipmentSlot slot = vestidas.get(r.nextInt(vestidas.size()));
                ItemStack peca = p.getItemBySlot(slot).copy();
                p.setItemSlot(slot, ItemStack.EMPTY);
                g.pegarNoBico(peca);
                g.falar("Essa peça combina mais comigo");
            }
            case 2 -> { // roubar e comer comida
                if (!g.bicoLivre()) return false;
                for (int i = 0; i < 36; i++) {
                    if (inv.getItem(i).has(DataComponents.FOOD)) {
                        g.comer(inv.removeItem(i, 1));
                        g.falar("Isso aqui era seu? Era");
                        return true;
                    }
                }
                return false;
            }
            case 3 -> { // trocar dois espaços da barra
                int a = r.nextInt(9);
                int b = (a + 1 + r.nextInt(8)) % 9;
                ItemStack um = inv.getItem(a).copy();
                ItemStack dois = inv.getItem(b).copy();
                if (um.isEmpty() && dois.isEmpty()) return false;
                inv.setItem(a, dois);
                inv.setItem(b, um);
                g.quack();
            }
            case 4 -> { // mudar o item selecionado
                int novo = (inv.getSelectedSlot() + 1 + r.nextInt(8)) % 9;
                inv.setSelectedSlot(novo);
                p.connection.send(new ClientboundSetHeldSlotPacket(novo));
                g.quack();
            }
            case 5 -> g.pularNaCara(p);
            case 6 -> {
                Ganso.empurrar(p, 1.1);
                g.falar(Falas.sortear(r, "Opa, foi sem querer querendo", "Sai da frente", "Tropeçou?"));
            }
            case 7 -> { // pegar item do chão
                if (!g.bicoLivre()) return false;
                List<ItemEntity> chao = level.getEntitiesOfClass(ItemEntity.class, g.getBoundingBox().inflate(10), ItemEntity::isAlive);
                if (chao.isEmpty()) return false;
                ItemEntity alvo = chao.get(r.nextInt(chao.size()));
                ItemStack item = alvo.getItem().copy();
                alvo.discard();
                g.teleportTo(alvo.getX(), alvo.getY(), alvo.getZ());
                g.pegarNoBico(item);
                g.falar("Caiu no chão, é do ganso");
            }
            case 8 -> { // chamar um monstro e dar carona
                if (level.getDifficulty() == Difficulty.PEACEFUL || !g.getPassengers().isEmpty()) return false;
                List<Monster> perto = level.getEntitiesOfClass(Monster.class, g.getBoundingBox().inflate(20),
                        m -> m.isAlive() && !m.isPassenger() && m.getBbWidth() < 1.5F && m.getBbHeight() < 2.5F
                                && m.getType() != EntityType.CREEPER);
                Monster mob = perto.isEmpty() ? null : perto.get(r.nextInt(perto.size()));
                if (mob == null) {
                    mob = EntityType.ZOMBIE.create(level, EntitySpawnReason.MOB_SUMMONED);
                    if (mob == null) return false;
                    mob.snapTo(g.getX(), g.getY(), g.getZ(), g.getYRot(), 0.0F);
                    level.addFreshEntity(mob);
                }
                mob.setTarget(p);
                g.carregar(mob);
                g.falar("Trouxe um amigo pra te conhecer");
            }
            case 9 -> { // susto
                g.teleportTo(p.getX() - p.getLookAngle().x * 2, p.getY(), p.getZ() - p.getLookAngle().z * 2);
                g.som(GansoMod.CREEPER, 1.0F);
            }
            case 10 -> { // fechar baú/forno/mesa
                if (p.containerMenu == p.inventoryMenu) return false;
                p.closeContainer();
                g.falar("Chega de mexer nisso");
            }
            case 11 -> { // acordar
                if (!p.isSleeping()) return false;
                p.stopSleepInBed(true, true);
                g.falar("BOM DIA");
            }
            case 12 -> { // arrancar do barco, cavalo, carrinho
                if (!p.isPassenger()) return false;
                p.stopRiding();
                g.falar("Sem carona pra você");
            }
            case 13 -> { // presente inútil
                ItemStack presente = new ItemStack(Items.EGG);
                presente.set(DataComponents.CUSTOM_NAME, Component.literal("Presente (não é)"));
                g.spawnAtLocation(level, presente);
                g.falar("Fiz isso pra você. Literalmente");
            }
            case 14 -> { // conquista falsa
                level.getServer().getPlayerList().broadcastSystemMessage(Component.literal(
                        p.getName().getString() + " alcançou o progresso §a[" + Falas.sortear(r,
                                "Vítima do Ganso", "Perdeu pra uma Ave", "Onde Está Minha Bota?") + "]"), false);
                g.quack();
            }
            default -> {
                return false;
            }
        }
        return true;
    }
}
