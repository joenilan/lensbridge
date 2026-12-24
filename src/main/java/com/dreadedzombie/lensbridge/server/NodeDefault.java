package com.dreadedzombie.lensbridge.server;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSetSupplier;
import net.neoforged.neoforge.server.permission.nodes.PermissionDynamicContext;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import org.jspecify.annotations.Nullable;

/**
 * A permission node's default answer, for every NeoForge 26.4.x. 26.4.1.4-beta changed the first parameter of
 * {@code PermissionResolver.resolve} from ServerPlayer to PermissionSetSupplier, so a lambda built against one side
 * throws AbstractMethodError on the other. This class has both methods; whichever NeoForge it is compiled against, one
 * implements the interface and the other is the extra (hence no {@code @Override}, and Object as the return type).
 */
@SuppressWarnings({"rawtypes", "unchecked"})
final class NodeDefault implements PermissionNode.PermissionResolver {
    /** PermissionSetSupplier.player(), which NeoForge added together with the new parameter; null before that. */
    private static final @Nullable Method PLAYER = playerMethod();

    private final Function<@Nullable ServerPlayer, ?> answer;

    NodeDefault(Function<@Nullable ServerPlayer, ?> answer) {
        this.answer = answer;
    }

    /** NeoForge up to 26.4.1.3-beta. */
    public Object resolve(@Nullable ServerPlayer player, @Nullable UUID uuid, PermissionDynamicContext... context) {
        return this.answer.apply(player);
    }

    /** NeoForge 26.4.1.4-beta and newer. */
    public Object resolve(@Nullable PermissionSetSupplier who, @Nullable UUID uuid, PermissionDynamicContext... context) {
        return this.answer.apply(playerOf(who));
    }

    /**
     * The player being asked about, or null. NeoForge 26.4.1.4-beta and newer usually hands over a wrapper (a
     * ParseContext) that is neither a ServerPlayer nor a CommandSourceStack; only its player() knows who it is.
     */
    private static @Nullable ServerPlayer playerOf(@Nullable PermissionSetSupplier who) {
        if (who instanceof ServerPlayer player) {
            return player;
        }
        if (who instanceof CommandSourceStack source) {
            return source.getPlayer();
        }
        if (who == null || PLAYER == null) {
            return null;
        }
        try {
            return (ServerPlayer) PLAYER.invoke(who);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("NeoForge could not say which player a permission check is for", e);
        }
    }

    private static @Nullable Method playerMethod() {
        try {
            return PermissionSetSupplier.class.getMethod("player");
        } catch (NoSuchMethodException olderNeoForge) {
            return null;
        }
    }
}
