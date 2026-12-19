package cycle;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundResourcePackPopPacket;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/** All network I/O for the downloads is handled by Minecraft's client pack manager. */
final class SeasonPacks {
    // Vanilla replaces an existing pack with the same UUID. Never pop other server packs.
    static final UUID ID=UUID.fromString("6c2916ad-b3e6-4170-9cb4-508dad5d2097");
    private static final String BASE="https://raw.githubusercontent.com/Stoppedwumm/cycles/13c18c3991dad207e891c73b30179e281f25fdd1/packs/";
    private static final String[] HASHES={
        "dd1e2eb1fa937219fd8677d06dda9a579050c9d4",
        "886280300877c78f434d43c711de8a190311ebf0",
        "1fbaedeb12f793ca16849cdb7ca5f5a843fda9a7",
        "eaf73e1af7d2545f8fde60fbd9ac34e5b7eecd7b"
    };
    // Connection identity survives respawns and dimension changes, but changes on reconnect.
    private final Map<ServerGamePacketListenerImpl,Integer> sent=new WeakHashMap<>();

    void sync(MinecraftServer server,int phase) {
        if(!server.isDedicatedServer() || (phase<0 && sent.isEmpty())) return;
        for(var player:server.getPlayerList().getPlayers()) {
            var connection=player.connection;
            if(connection==null) continue;
            var packet=transition(sent.getOrDefault(connection,-1),phase);
            if(packet==null) continue;
            connection.send(packet);
            if(phase<0) sent.remove(connection);
            else sent.put(connection,phase/16);
        }
    }

    static Packet<?> transition(int previousSeason,int phase) {
        int season=phase<0 ? -1 : phase/16;
        if(previousSeason==season) return null;
        if(season<0) return new ClientboundResourcePackPopPacket(Optional.of(ID));
        return new ClientboundResourcePackPushPacket(ID,BASE+Rules.NAMES[season]+".zip",
            HASHES[season],false,Optional.of(Component.literal(
                "Cycle offers seasonal grass and foliage colors. The pack changes with the seasons.")));
    }
}
