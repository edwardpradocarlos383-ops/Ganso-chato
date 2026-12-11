package com.ganso;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public class Ganso extends PathfinderMob {
    private UUID dono;
    private Minievento evento;
    private ServerPlayer atacante;

    private int proximaFala = 200;
    private int proximaTravessura = 160;
    private int proximoEvento = 3600 + (int) (Math.random() * 3600);
    private int paz;
    private int fugindo;
    private int comendo;
    private int naCara;
    private int jockey;
    private int recargaLuta;

    public Ganso(EntityType<? extends Ganso> tipo, Level level) {
        super(tipo, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    // ---------- identidade ----------

    public void setDono(ServerPlayer player) {
        dono = player.getUUID();
    }

    public boolean ehDono(ServerPlayer player) {
        return player.getUUID().equals(dono);
    }

    public void setNome(String nome) {
        String limpo = nome.length() > 24 ? nome.substring(0, 24) : nome;
        // Branco com sombra laranja, pra destacar como nick de player.
        setCustomName(Component.literal(limpo)
                .withStyle(s -> s.withColor(0xFFFFFF).withBold(true).withShadowColor(0xFFC85A00)));
        setCustomNameVisible(true);
    }

    private String nome() {
        return getCustomName() == null ? "Ganso" : getCustomName().getString();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (dono != null) {
            output.store("Dono", UUIDUtil.CODEC, dono);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        dono = input.read("Dono", UUIDUtil.CODEC).orElse(null);
        setNoGravity(false); // caso o mundo tenha sido salvo no meio de um pulo
    }

    // ---------- imortalidade ----------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof ServerPlayer player) {
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + 1.2, getZ(), 3, 0.3, 0.2, 0.3, 0.0);
            quack();
            if (evento != null) {
                evento.tocou(player);
            } else if (random.nextInt(3) == 0) {
                falar(Falas.sortear(random, "Bater em ganso? Que feio", "Nem fez cócegas", "Isso vai pro meu caderninho"));
                empurrar(player, 0.9);
            }
        }
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distancia) {
        return false;
    }

    /** Mobs montados não podem dirigir o ganso: quem manda é ele. */
    @Override
    public LivingEntity getControllingPassenger() {
        return null;
    }

    /** Nenhum item roubado se perde, mesmo se o ganso for apagado. */
    @Override
    public void remove(RemovalReason motivo) {
        if (motivo.shouldDestroy() && level() instanceof ServerLevel) {
            soltarItem();
        }
        super.remove(motivo);
    }

    public void irEmbora() {
        if (evento != null) {
            evento.cancelar();
            evento = null;
        }
        soltarItem();
        ejectPassengers();
        discard();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        Vec3 v = getDeltaMovement();
        if (!onGround() && v.y < 0) {
            setDeltaMovement(v.multiply(1.0, 0.6, 1.0));
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp) {
            if (evento != null) {
                evento.tocou(sp);
            } else {
                quack();
                falar(Falas.sortear(random, "Tira a mão de mim", "Carinho custa um item", "Não sou galinha, respeita"));
                empurrar(sp, 0.7);
            }
        }
        return InteractionResult.SUCCESS;
    }

    // ---------- cérebro ----------

    private ServerPlayer alvo(ServerLevel level) {
        if (dono != null) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(dono);
            if (p != null) {
                return p;
            }
        }
        return level.getNearestPlayer(this, 64.0) instanceof ServerPlayer sp ? sp : null;
    }

    public void seguirAte(ServerPlayer p) {
        if (evento != null) {
            evento.cancelar();
            evento = null;
        }
        ejectPassengers();
        teleportTo((ServerLevel) p.level(), p.getX(), p.getY(), p.getZ(), Set.of(), getYRot(), getXRot(), false);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        ServerPlayer p = alvo(level);
        if (p == null || !p.isAlive() || p.isSpectator() || p.level() != level) {
            getNavigation().stop();
            if (evento != null) {
                evento.cancelar();
                evento = null;
            }
            return;
        }

        if (evento != null) {
            if (evento.tick()) {
                evento = null;
                proximoEvento = 4800 + random.nextInt(4800);
            }
            return;
        }

        if (distanceToSqr(p) > 32 * 32 || getY() < level.getMinY()) {
            teleportTo(p.getX(), p.getY(), p.getZ());
            return;
        }
        getLookControl().setLookAt(p, 30.0F, 30.0F);

        if (jockey > 0 && --jockey == 0) {
            ejectPassengers();
        }

        if (naCara > 0) {
            ficarNaCara(p);
            return;
        }

        if (--proximaFala <= 0) {
            falar(Falas.paraSituacao(p, random));
            proximaFala = 500 + random.nextInt(700);
        }

        if (comendo > 0) {
            mastigar(level);
            return;
        }

        if (fugindo > 0) {
            fugir(p);
            return;
        }

        if (paz > 0) {
            paz--;
        } else {
            if (recargaLuta > 0) {
                recargaLuta--;
            } else if (lutando(p) && distanceToSqr(p) < 36 && random.nextInt(30) == 0) {
                if (roubar(p, p.getInventory().getSelectedSlot())) {
                    falar("Vai lutar com o quê agora?");
                    recargaLuta = 900;
                    return;
                }
            }
            if (--proximoEvento <= 0) {
                iniciarEvento(null);
                return;
            }
            if (jockey == 0 && --proximaTravessura <= 0) {
                if (distanceToSqr(p) < 9) {
                    Travessuras.aprontar(this, level, p);
                    proximaTravessura = 200 + random.nextInt(400);
                } else {
                    getNavigation().moveTo(p, 1.4);
                    proximaTravessura = 1;
                }
                return;
            }
        }

        if (tickCount % 10 == 0) {
            if (distanceToSqr(p) > 9) {
                getNavigation().moveTo(p, 1.1);
            } else {
                getNavigation().stop();
            }
        }
    }

    private static boolean lutando(ServerPlayer p) {
        return (p.getLastHurtMob() != null && p.tickCount - p.getLastHurtMobTimestamp() < 60)
                || (p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < 60);
    }

    // ---------- roubo ----------

    public boolean bicoLivre() {
        return getMainHandItem().isEmpty();
    }

    /** Pega a pilha de um espaço do inventário, leva no bico e foge. */
    public boolean roubar(ServerPlayer p, int slot) {
        if (!bicoLivre() || p.getInventory().getItem(slot).isEmpty()) {
            return false;
        }
        ItemStack item = p.getInventory().getItem(slot).copy();
        p.getInventory().setItem(slot, ItemStack.EMPTY);
        pegarNoBico(item);
        return true;
    }

    public void pegarNoBico(ItemStack item) {
        setItemSlot(EquipmentSlot.MAINHAND, item);
        fugindo = 140;
        quack();
    }

    public void comer(ItemStack comida) {
        setItemSlot(EquipmentSlot.MAINHAND, comida);
        comendo = 80;
        quack();
    }

    private void mastigar(ServerLevel level) {
        ItemStack comida = getMainHandItem();
        if (comida.isEmpty()) {
            comendo = 0;
            return;
        }
        comendo--;
        if (comendo % 8 == 0) {
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, comida.copy()),
                    getX(), getY() + 0.9, getZ(), 8, 0.2, 0.1, 0.2, 0.05);
            som(GansoMod.COMER, 1.0F);
        }
        if (comendo == 0) {
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            falar(Falas.sortear(random, "Estava ótimo. Faltou sal", "Obrigado pelo lanche", "Burp. Digo"));
        }
    }

    private void fugir(ServerPlayer p) {
        fugindo--;
        if (getNavigation().isDone() || fugindo % 20 == 0) {
            Vec3 longe = position().subtract(p.position()).multiply(1, 0, 1).normalize();
            getNavigation().moveTo(
                    getX() + longe.x * 8 + random.nextInt(7) - 3, getY(),
                    getZ() + longe.z * 8 + random.nextInt(7) - 3, 1.7);
        }
        if (fugindo == 0 || distanceToSqr(p) > 18 * 18) {
            fugindo = 0;
            soltarItem();
        }
    }

    public void soltarItem() {
        ItemStack item = getMainHandItem();
        if (item.isEmpty() || !(level() instanceof ServerLevel level)) {
            return;
        }
        ItemEntity solto = new ItemEntity(level, getX(), getY() + 0.5, getZ(), item.copy());
        solto.setPickUpDelay(30);
        solto.setUnlimitedLifetime(); // não some com o tempo
        level.addFreshEntity(solto);
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        comendo = 0;
        fugindo = 0;
    }

    // ---------- pulo na cara ----------

    public void pularNaCara(ServerPlayer p) {
        naCara = 45;
        setNoGravity(true);
        titulo(p, "QUACK QUACK", "não vê nada, né?");
        Travessuras.cegar(p, 45);
    }

    private void ficarNaCara(ServerPlayer p) {
        naCara--;
        Vec3 frente = p.getEyePosition().add(p.getLookAngle().scale(0.55));
        setPos(frente.x, frente.y - 0.9, frente.z);
        setDeltaMovement(Vec3.ZERO);
        setYRot(p.getYRot() + 180.0F);
        setYHeadRot(p.getYRot() + 180.0F);
        if (naCara % 8 == 0) {
            quack();
        }
        if (naCara == 0) {
            setNoGravity(false);
        }
    }

    // ---------- barulho e interface ----------

    public void quack() {
        som(GansoMod.QUACK, 0.9F + random.nextFloat() * 0.2F);
    }

    public void som(SoundEvent som, float tom) {
        level().playSound(null, getX(), getY(), getZ(), som, SoundSource.NEUTRAL, 1.2F, tom);
    }

    public void falar(String texto) {
        if (level() instanceof ServerLevel level) {
            level.getServer().getPlayerList().broadcastSystemMessage(
                    Component.literal("<" + nome() + "> " + texto + ", quack quack"), false);
        }
        quack();
    }

    public static void titulo(ServerPlayer p, String grande, String pequeno) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(3, 30, 8));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(pequeno)));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(grande)));
    }

    public static void empurrar(ServerPlayer p, double forca) {
        double angulo = Math.random() * Math.PI * 2;
        p.push(Math.cos(angulo) * forca, 0.25, Math.sin(angulo) * forca);
        p.hurtMarked = true;
    }

    // ---------- jockey ----------

    public void carregar(Mob mob) {
        if (mob.startRiding(this, true, true)) {
            jockey = 400;
        }
    }

    // ---------- eventos ----------

    public boolean iniciarEvento(Minievento.Tipo tipo) {
        if (evento != null || !(level() instanceof ServerLevel level)) {
            return false;
        }
        ServerPlayer p = alvo(level);
        if (p == null || p.level() != level) {
            return false;
        }
        soltarItem();
        ejectPassengers();
        naCara = 0;
        setNoGravity(false);
        getNavigation().stop();
        if (tipo == null) {
            Minievento.Tipo[] tipos = Minievento.Tipo.values();
            tipo = tipos[random.nextInt(tipos.length)];
        }
        evento = new Minievento(this, p, tipo);
        return true;
    }

    public void premiar(ServerPlayer p, ItemStack premio) {
        paz = 2400;
        if (!p.getInventory().add(premio)) {
            p.drop(premio, false);
        }
        falar("Tá, você ganhou. Dois minutos de paz. Aproveite");
    }

    public void punir(ServerPlayer p) {
        falar("Perdeu! Agora aguenta");
        pularNaCara(p);
        proximaTravessura = 60;
    }

    /** Um ponto próximo onde o ganso cabe de pé. */
    public BlockPos acharEsconderijo(BlockPos centro) {
        Level level = level();
        List<BlockPos> bons = new ArrayList<>();
        for (int i = 0; i < 200 && bons.size() < 10; i++) {
            BlockPos pos = centro.offset(random.nextInt(33) - 16, random.nextInt(9) - 4, random.nextInt(33) - 16);
            if (pos.distSqr(centro) > 64
                    && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                    && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()
                    && level.getFluidState(pos).isEmpty()) {
                bons.add(pos);
            }
        }
        return bons.isEmpty() ? null : bons.get(random.nextInt(bons.size()));
    }
}
