package com.ganso;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Um minievento por vez. Toda vitória dá prêmio e paz; toda derrota tem troco. */
public class Minievento {
    public enum Tipo {
        PEGA_GANSO("pega", "PEGUE O GANSO", "Toque nele 3 vezes em 45s"),
        PATO_PATO_GANSO("patopato", "PATO PATO GANSO", "Só toque quando eu disser GANSO!"),
        ESTATUA("estatua", "ESTÁTUA", "Parado quando aparecer PARE"),
        ESCONDE("esconde", "ESCONDE-ESCONDE", "Me ache em 60s. Siga o quente e frio"),
        OVO_QUENTE("ovo", "OVO QUENTE", "Selecione o ovo e toque em mim em 20s"),
        GANSO_MANDOU("mandou", "O GANSO MANDOU", "Só obedeça se o ganso mandar"),
        PEDAGIO("pedagio", "PEDÁGIO", "Me traga o que eu pedir");

        final String comando;
        final String titulo;
        final String regra;

        Tipo(String comando, String titulo, String regra) {
            this.comando = comando;
            this.titulo = titulo;
            this.regra = regra;
        }
    }

    private static final String NOME_OVO = "Ovo Quente";
    private static final String[] ORDENS = {"AGACHE", "PULE", "OLHE PRO CÉU", "OLHE PRO CHÃO"};
    private static final Item[] PEDIDOS = {Items.BREAD, Items.DIRT, Items.COBBLESTONE, Items.STICK};

    private final Ganso g;
    private final ServerPlayer p;
    private final Tipo tipo;
    private final RandomSource r;

    private int t;
    private int pontos;
    private int rodada;
    private boolean terminou;
    private boolean sinal;     // GANSO dito / PARE ativo / ordem valendo
    private boolean obedeceu;
    private int ordem;
    private int fase;          // contagem dentro da rodada
    private Item pedido;
    private Vec3 parado;
    private float olhar;

    public Minievento(Ganso g, ServerPlayer p, Tipo tipo) {
        this.g = g;
        this.p = p;
        this.tipo = tipo;
        this.r = g.getRandom();
        Ganso.titulo(p, tipo.titulo, tipo.regra);
        g.falar("Hora de brincar: " + tipo.titulo + ". " + tipo.regra);
        switch (tipo) {
            case ESCONDE -> {
                BlockPos pos = g.acharEsconderijo(p.blockPosition());
                if (pos != null) {
                    g.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                }
            }
            case OVO_QUENTE -> {
                ItemStack ovo = new ItemStack(Items.EGG);
                ovo.set(DataComponents.CUSTOM_NAME, Component.literal(NOME_OVO));
                if (!p.getInventory().add(ovo)) {
                    p.drop(ovo, false);
                }
            }
            case PEDAGIO -> {
                pedido = PEDIDOS[r.nextInt(PEDIDOS.length)];
                g.falar("Quero 1x " + new ItemStack(pedido).getHoverName().getString() + ". Toque em mim segurando. 90s");
            }
            default -> {
            }
        }
    }

    /** @return true quando o evento acabou. */
    public boolean tick() {
        if (terminou) {
            return true;
        }
        t++;
        if (t < 60) { // tempo para ler a regra
            return false;
        }
        switch (tipo) {
            case PEGA_GANSO -> pegaGanso();
            case PATO_PATO_GANSO -> patoPato();
            case ESTATUA -> estatua();
            case ESCONDE -> esconde();
            case OVO_QUENTE -> ovoQuente();
            case GANSO_MANDOU -> gansoMandou();
            case PEDAGIO -> pedagio();
        }
        return terminou;
    }

    private void ganhou(ItemStack premio) {
        limpar();
        terminou = true;
        g.premiar(p, premio);
    }

    private void perdeu() {
        limpar();
        terminou = true;
        g.punir(p);
    }

    public void cancelar() {
        limpar();
        terminou = true;
    }

    private void limpar() {
        if (tipo == Tipo.OVO_QUENTE) {
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                if (ehOvo(p.getInventory().getItem(i))) {
                    p.getInventory().setItem(i, ItemStack.EMPTY);
                }
            }
        }
    }

    private static boolean ehOvo(ItemStack s) {
        return s.is(Items.EGG) && s.getHoverName().getString().equals(NOME_OVO);
    }

    private void barra(String texto) {
        p.displayClientMessage(Component.literal(texto), true);
    }

    private void correr(double velocidade) {
        if (g.getNavigation().isDone() || t % 20 == 0 || g.distanceToSqr(p) < 12) {
            Vec3 longe = g.position().subtract(p.position()).multiply(1, 0, 1).normalize();
            g.getNavigation().moveTo(g.getX() + longe.x * 7 + r.nextInt(9) - 4, g.getY(),
                    g.getZ() + longe.z * 7 + r.nextInt(9) - 4, velocidade);
        }
        if (g.distanceToSqr(p) > 20 * 20) {
            g.teleportTo(p.getX() + r.nextInt(9) - 4, p.getY(), p.getZ() + r.nextInt(9) - 4);
        }
    }

    private void pegaGanso() {
        correr(1.5);
        int resta = (960 - t) / 20;
        barra("Toques: " + pontos + "/3  |  " + resta + "s");
        if (t >= 960) {
            perdeu();
        }
    }

    private void patoPato() {
        double angulo = t * 0.09;
        g.getNavigation().moveTo(p.getX() + Math.cos(angulo) * 2.5, p.getY(), p.getZ() + Math.sin(angulo) * 2.5, 1.3);
        fase++;
        if (sinal) {
            if (fase > 40) {
                perdeu(); // demorou
            }
        } else if (fase >= 25) {
            fase = 0;
            rodada++;
            if (rodada >= 4 && (r.nextInt(4) == 0 || rodada >= 12)) {
                sinal = true;
                Ganso.titulo(p, "GANSO!", "TOQUE NELE!");
            } else {
                // pegadinhas para quem se apressa
                Ganso.titulo(p, rodada > 2 && r.nextInt(4) == 0 ? "GANCHO..." : "pato...", "");
            }
            g.quack();
        }
    }

    private void estatua() {
        g.getNavigation().stop();
        g.getLookControl().setLookAt(p, 30.0F, 30.0F);
        fase--;
        if (fase <= 0) {
            sinal = !sinal;
            if (sinal) {
                rodada++;
                fase = 50;
                Ganso.titulo(p, "PARE!", "nem a cabeça");
            } else {
                if (rodada >= 4) {
                    ganhou(new ItemStack(Items.GOLDEN_APPLE));
                    return;
                }
                fase = 30 + r.nextInt(50);
                Ganso.titulo(p, "pode andar", "");
            }
            g.quack();
        } else if (sinal) {
            if (fase == 38) { // pouco mais de meio segundo para reagir
                parado = p.position();
                olhar = p.getYRot();
            } else if (fase < 38 && (p.position().distanceToSqr(parado) > 0.06 || Math.abs(p.getYRot() - olhar) > 8)) {
                perdeu();
            }
        }
    }

    private void esconde() {
        g.getNavigation().stop();
        double d = Math.sqrt(g.distanceToSqr(p));
        barra((d < 5 ? "§cPELANDO" : d < 10 ? "§6Quente" : d < 18 ? "§eMorno" : "§bGelado") + "§f  |  " + (1260 - t) / 20 + "s");
        if (t % 100 == 0) {
            g.quack();
        }
        if (t % 200 == 0) {
            ((ServerLevel) g.level()).sendParticles(ParticleTypes.NOTE, g.getX(), g.getY() + 2, g.getZ(), 5, 0.2, 0.5, 0.2, 1.0);
        }
        if (t >= 1260) {
            perdeu();
        }
    }

    private void ovoQuente() {
        correr(1.25);
        int resta = (460 - t) / 20;
        barra("§cO ovo explode em " + resta + "s (de mentira. ou não)");
        if (t % Math.max(4, resta) == 0) {
            g.quack();
        }
        if (t >= 460) {
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), GansoMod.CREEPER,
                    net.minecraft.sounds.SoundSource.NEUTRAL, 1.0F, 1.0F);
            ((ServerLevel) p.level()).sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 1, p.getZ(), 3, 0.5, 0.5, 0.5, 0.0);
            Ganso.empurrar(p, 1.5);
            perdeu();
        }
    }

    private void gansoMandou() {
        g.getNavigation().stop();
        g.getLookControl().setLookAt(p, 30.0F, 30.0F);
        if (fase == 0) {
            if (rodada == 5) {
                ganhou(new ItemStack(Items.EMERALD, 3));
                return;
            }
            rodada++;
            ordem = r.nextInt(ORDENS.length);
            sinal = r.nextInt(3) != 0; // o ganso mandou mesmo?
            obedeceu = false;
            fase = 60;
            parado = p.position();
            Ganso.titulo(p, ORDENS[ordem], sinal ? "o ganso mandou" : "alguém mandou");
            g.quack();
            return;
        }
        fase--;
        // meio segundo de tolerância para a ordem anterior
        if (fase < 50) {
            boolean fazendo = switch (ordem) {
                case 0 -> p.isShiftKeyDown();
                case 1 -> p.getY() > parado.y + 0.4;
                case 2 -> p.getXRot() < -60;
                default -> p.getXRot() > 60;
            };
            obedeceu |= fazendo;
        }
        if (fase == 0 && obedeceu != sinal) {
            perdeu();
        }
    }

    private void pedagio() {
        g.getLookControl().setLookAt(p, 30.0F, 30.0F);
        if (t % 10 == 0 && g.distanceToSqr(p) > 4) {
            g.getNavigation().moveTo(p, 1.4);
        }
        if (g.distanceToSqr(p) < 4 && t % 25 == 0) {
            Ganso.empurrar(p, 0.6);
            g.quack();
        }
        if (t >= 1800) {
            perdeu();
        }
    }

    /** Jogador bateu ou clicou no ganso durante o evento. */
    public void tocou(ServerPlayer quem) {
        if (terminou || quem != p || t < 60) {
            return;
        }
        switch (tipo) {
            case PEGA_GANSO -> {
                pontos++;
                if (pontos >= 3) {
                    ganhou(new ItemStack(Items.DIAMOND));
                } else {
                    g.teleportTo(p.getX() + r.nextInt(11) - 5, p.getY() + 1, p.getZ() + r.nextInt(11) - 5);
                    g.quack();
                }
            }
            case PATO_PATO_GANSO -> {
                if (sinal) {
                    ganhou(new ItemStack(Items.COOKIE, 8));
                } else {
                    perdeu();
                }
            }
            case ESCONDE -> ganhou(new ItemStack(Items.GOLDEN_CARROT, 5));
            case OVO_QUENTE -> {
                if (ehOvo(p.getMainHandItem())) {
                    ganhou(new ItemStack(Items.CAKE));
                }
            }
            case PEDAGIO -> {
                if (p.getMainHandItem().is(pedido)) {
                    p.getMainHandItem().shrink(1);
                    ganhou(new ItemStack(Items.EMERALD));
                }
            }
            default -> {
            }
        }
    }
}
