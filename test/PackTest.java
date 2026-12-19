package cycle;

import java.nio.file.*;
import java.util.*;
import java.security.MessageDigest;
import javax.imageio.ImageIO;
import net.minecraft.SharedConstants;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.network.protocol.common.ClientboundResourcePackPopPacket;
import net.minecraft.server.Bootstrap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.resources.Identifier;

public class PackTest {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        assert SeasonPacks.transition(-1,-1)==null;
        for(int i=0;i<4;i++) {
            String season=Rules.NAMES[i];
            var push=(ClientboundResourcePackPushPacket)SeasonPacks.transition(-1,i*16);
            assert !push.required() && push.id().equals(SeasonPacks.ID);
            assert push.url().startsWith("https://") && push.url().endsWith("/"+season+".zip");
            for(int step=0;step<16;step++) assert SeasonPacks.transition(i,i*16+step)==null;
            assert push.equals(SeasonPacks.transition((i+3)%4,i*16));
            var pop=(ClientboundResourcePackPopPacket)SeasonPacks.transition(i,-1);
            assert pop.id().orElseThrow().equals(push.id());
            var path=Path.of("../packs",season+".zip");
            var sha=MessageDigest.getInstance("SHA-1").digest(Files.readAllBytes(path));
            assert push.hash().equals(HexFormat.of().formatHex(sha));
            var location=new PackLocationInfo(season,Component.literal(season),PackSource.SERVER,Optional.empty());
            var supplier=new FilePackResources.FileResourcesSupplier(path);
            try(var pack=supplier.openPrimary(location)) {
                var meta=Objects.requireNonNull(pack.getMetadataSection(PackMetadataSection.CLIENT_TYPE));
                for(String name:List.of("grass","foliage","dry_foliage")) {
                    var id=Identifier.fromNamespaceAndPath("minecraft","textures/colormap/"+name+".png");
                    try(var input=pack.getResource(PackType.CLIENT_RESOURCES,id).get()) {
                        var img=ImageIO.read(input);
                        if(img.getWidth()!=256 || img.getHeight()!=256 || img.getRGB(0,0)==img.getRGB(255,255))
                            throw new AssertionError(name);
                    }
                }
                System.out.println(season+" "+meta.supportedFormats());
            }
        }
    }
}
