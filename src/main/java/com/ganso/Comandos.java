package com.ganso;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;

public final class Comandos {
    private static final int MAXIMO = 10;

    public static void registrar(CommandDispatcher<CommandSourceStack> dispatcher) {
        var evento = Commands.literal("evento")
                .executes(c -> evento(c, null));
        for (Minievento.Tipo tipo : Minievento.Tipo.values()) {
            evento.then(Commands.literal(tipo.comando).executes(c -> evento(c, tipo)));
        }
        dispatcher.register(Commands.literal("ganso")
                .then(Commands.literal("invocar")
                        .executes(c -> invocar(c, "Ganso"))
                        .then(Commands.argument("nome", StringArgumentType.greedyString())
                                .executes(c -> invocar(c, StringArgumentType.getString(c, "nome")))))
                .then(Commands.literal("nome")
                        .then(Commands.argument("nome", StringArgumentType.greedyString())
                                .executes(c -> renomear(c, StringArgumentType.getString(c, "nome")))))
                .then(Commands.literal("remover").executes(Comandos::remover))
                .then(evento));
    }

    private static List<Ganso> todos(CommandSourceStack source) {
        List<Ganso> lista = new ArrayList<>();
        for (ServerLevel level : source.getServer().getAllLevels()) {
            lista.addAll(level.getEntities(GansoMod.GANSO, g -> true));
        }
        return lista;
    }

    /** Os gansos do jogador; se ele não tiver nenhum, não mexe nos dos outros. */
    private static List<Ganso> meus(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        return todos(c.getSource()).stream().filter(g -> g.ehDono(player)).toList();
    }

    private static int invocar(CommandContext<CommandSourceStack> c, String nome) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        if (todos(c.getSource()).size() >= MAXIMO) {
            c.getSource().sendFailure(Component.literal("Já tem ganso demais. Use /ganso remover."));
            return 0;
        }
        ServerLevel level = (ServerLevel) player.level();
        Ganso ganso = GansoMod.GANSO.create(level, EntitySpawnReason.COMMAND);
        if (ganso == null) {
            return 0;
        }
        ganso.snapTo(player.getX() + 1.5, player.getY(), player.getZ() + 1.5, player.getYRot(), 0.0F);
        ganso.setDono(player);
        ganso.setNome(nome);
        level.addFreshEntity(ganso);
        ganso.falar("Cheguei. Pode comemorar");
        return 1;
    }

    private static int renomear(CommandContext<CommandSourceStack> c, String nome) throws CommandSyntaxException {
        List<Ganso> gansos = meus(c);
        if (gansos.isEmpty()) {
            c.getSource().sendFailure(Component.literal("Você não tem nenhum ganso por perto."));
            return 0;
        }
        gansos.forEach(g -> g.setNome(nome));
        gansos.get(0).falar("Nome novo, mesma falta de educação");
        return gansos.size();
    }

    private static int remover(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        List<Ganso> gansos = meus(c);
        gansos.forEach(Ganso::irEmbora);
        c.getSource().sendSuccess(() -> Component.literal("Gansos removidos: " + gansos.size()), false);
        return gansos.size();
    }

    private static int evento(CommandContext<CommandSourceStack> c, Minievento.Tipo tipo) throws CommandSyntaxException {
        List<Ganso> gansos = meus(c);
        if (gansos.isEmpty() || !gansos.get(0).iniciarEvento(tipo)) {
            c.getSource().sendFailure(Component.literal("Sem ganso disponível (ou já tem um evento rolando)."));
            return 0;
        }
        return 1;
    }
}
